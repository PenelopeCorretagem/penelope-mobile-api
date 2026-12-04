package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AdvertisementJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.SpringAdvertisementRepository;
import com.penelopec.penelopemobileapi.favorite.infrastructure.FavoriteJpaEntity;
import com.penelopec.penelopemobileapi.favorite.infrastructure.SpringFavoriteRepository;
import com.penelopec.penelopemobileapi.notification.config.DeepLinkProperties;
import com.penelopec.penelopemobileapi.notification.config.NotificationProperties;
import com.penelopec.penelopemobileapi.notification.domain.DeviceTokenRepository;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationPreferenceRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class NewPropertyNotificationJob {

  private final SpringAdvertisementRepository advertisements;
  private final SpringFavoriteRepository favorites;
  private final NotificationRepository notifications;
  private final DeviceTokenRepository deviceTokens;
  private final NotificationPreferenceRepository preferences;
  private final NotificationService notificationService;
  private final DeepLinkProperties deepLinkProperties;
  private final NotificationProperties properties;
  private final Clock clock;

  @Scheduled(cron = "${app.notification.scheduling.new-property.cron:0 */30 * * * *}", zone = "${app.notification.scheduling.new-property.zone:America/Sao_Paulo}")
  @SchedulerLock(name = "newPropertyNotificationJob", lockAtMostFor = "PT25M", lockAtLeastFor = "${app.notification.scheduling.new-property.lock-at-least-for:PT5M}")
  @Transactional
  public void sendNewPropertyNotifications() {
    log.info("Starting new property notification job");
    try {
      Instant now = clock.instant();
      LocalDateTime yesterday = LocalDateTime.ofInstant(now.minusSeconds(24 * 60 * 60), ZoneId.of("America/Sao_Paulo"));

      List<AdvertisementJpaEntity> newProperties = advertisements.findByActiveTrueAndCreatedAtAfter(yesterday);
      if (newProperties.isEmpty()) {
        log.info("No new properties to notify");
        return;
      }

      Map<Long, Set<String>> userFavoriteCities = getUserFavoriteCities();
      Map<Long, Set<Long>> userNotifiedToday = getUserNotifiedToday();

      int sentCount = 0;

      for (AdvertisementJpaEntity property : newProperties) {
        List<Long> targetUsers = selectTargetUsers(property, userFavoriteCities, userNotifiedToday);
        if (targetUsers.isEmpty()) {
          continue;
        }

        for (Long userId : targetUsers) {
          // Check user preferences
          var prefs = preferences.findByUserId(userId).orElse(null);
          if (prefs == null || !prefs.isNewPropertiesEnabled()) {
            continue;
          }

          // Check if user has active device token to determine push status
          boolean hasToken = !deviceTokens.findActiveByUserId(userId).isEmpty();
          PushStatus pushStatus = hasToken ? PushStatus.PENDING : PushStatus.SKIPPED;

          String title = "Novo imóvel em " + property.getEstate().getAddress().getCity() + "!";
          String deepLink = deepLinkProperties.buildAdvertisementDeepLink(property.getId());

          Notification notification = Notification.createNewProperty(
            userId,
            "Novo imóvel disponível! 🏠",
            title,
            property.getId(),
            deepLink,
            pushStatus,
            clock.instant()
          );
          notifications.save(notification);

          if (pushStatus == PushStatus.PENDING) {
            notificationService.sendPushAsync(notification);
          }

          sentCount++;
          userNotifiedToday.computeIfAbsent(userId, k -> new HashSet<>()).add(property.getId());
        }
      }

      log.info("New property notification job completed. Sent {} notifications", sentCount);
    } catch (Exception e) {
      log.error("Error in new property notification job", e);
    }
  }

  private Map<Long, Set<String>> getUserFavoriteCities() {
    return favorites.findAll().stream()
      .collect(Collectors.groupingBy(
        FavoriteJpaEntity::getUserId,
        Collectors.mapping(f -> {
          AdvertisementJpaEntity ad = advertisements.findById(f.getAdvertisementId()).orElse(null);
          return ad != null ? ad.getEstate().getAddress().getCity() : null;
        }, Collectors.toSet())
      ));
  }

  private Map<Long, Set<Long>> getUserNotifiedToday() {
    LocalDate today = Instant.now().atZone(ZoneId.of("America/Sao_Paulo")).toLocalDate();
    Instant startOfDay = today.atStartOfDay(ZoneId.of("America/Sao_Paulo")).toInstant();
    Map<Long, Set<Long>> notificationsByUser = new HashMap<>();
    for (Notification notification : notifications.findByTypeAndCreatedAtAfter(NotificationType.NEW_PROPERTY, startOfDay)) {
      Long advertisementId = notification.getAdvertisementId();
      if (advertisementId == null) {
        continue;
      }

      notificationsByUser.computeIfAbsent(
        notification.getUserId(),
        userId -> new HashSet<>()
      ).add(advertisementId);
    }
    return notificationsByUser;
  }

  private List<Long> selectTargetUsers(AdvertisementJpaEntity property,
                                       Map<Long, Set<String>> userFavoriteCities,
                                       Map<Long, Set<Long>> userNotifiedToday) {
    String propertyCity = property.getEstate().getAddress().getCity();

    List<Long> usersWithFavoritesInCity = userFavoriteCities.entrySet().stream()
      .filter(e -> e.getValue().contains(propertyCity))
      .map(Map.Entry::getKey)
      .toList();

    List<Long> candidates = usersWithFavoritesInCity.isEmpty()
      ? new ArrayList<>(userFavoriteCities.keySet())
      : usersWithFavoritesInCity;

    return candidates.stream()
      .filter(userId -> {
        Set<Long> notifiedAdvertisements = userNotifiedToday.get(userId);
        return notifiedAdvertisements == null || !notifiedAdvertisements.contains(property.getId());
      })
      .limit(1000)
      .toList();
  }
}