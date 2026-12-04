package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.notification.config.NotificationProperties;
import com.penelopec.penelopemobileapi.notification.domain.DeviceToken;
import com.penelopec.penelopemobileapi.notification.domain.DeviceTokenRepository;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import com.penelopec.penelopemobileapi.notification.infrastructure.ExpoPushSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReceiptsJob {

  private final NotificationRepository notifications;
  private final DeviceTokenRepository deviceTokens;
  private final ExpoPushSender expoPushSender;
  private final NotificationProperties properties;
  private final Clock clock;

  @Scheduled(cron = "${app.notification.scheduling.receipts.cron:0 */15 * * * *}", zone = "${app.notification.scheduling.receipts.zone:America/Sao_Paulo}")
  @SchedulerLock(name = "receiptsJob", lockAtMostFor = "PT10M", lockAtLeastFor = "PT2M")
  @Transactional
  public void checkReceipts() {
    log.info("Starting receipts check job");
    try {
      int lookbackMinutes = properties.getScheduling().getReceipts().getLookbackMinutes();
      Instant since = clock.instant().minusSeconds(lookbackMinutes * 60L);

      List<Notification> sentNotifications = notifications.findPendingPushForReceipts(since);
      if (sentNotifications.isEmpty()) {
        log.info("No sent notifications to check receipts for");
        return;
      }

      // Build ticket-to-token map from notifications that have ticket IDs
      // Since we only store one ticketId per notification (first in batch),
      // we use the user's first active token as the likely token
      Map<String, String> ticketToToken = new HashMap<>();
      for (Notification notification : sentNotifications) {
        if (notification.getPushStatus() == PushStatus.SENT && notification.getPushTicketId() != null) {
          List<DeviceToken> userTokens = deviceTokens.findActiveByUserId(notification.getUserId());
          if (!userTokens.isEmpty()) {
            ticketToToken.put(notification.getPushTicketId(), userTokens.get(0).getExpoPushToken());
          }
        }
      }

      if (ticketToToken.isEmpty()) {
        log.info("No notifications with ticket IDs to check receipts for");
        return;
      }

      // Check receipts with ticket-to-token mapping
      Map<String, String> unregisteredTokens = expoPushSender.checkReceiptsWithTokens(ticketToToken);

      // Mark unregistered tokens as inactive
      for (String token : unregisteredTokens.values()) {
        DeviceToken deviceToken = deviceTokens.findByExpoPushToken(token).orElse(null);
        if (deviceToken != null && deviceToken.isActive()) {
          deviceToken.markInactive();
          deviceTokens.save(deviceToken);
          log.info("Marked device token as inactive: {}", token);
        }
      }

      log.info("Receipts check job completed. Unregistered tokens: {}", unregisteredTokens.size());
    } catch (Exception e) {
      log.error("Error in receipts check job", e);
    }
  }
}