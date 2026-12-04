package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.auth.domain.AuthErrorCode;
import com.penelopec.penelopemobileapi.auth.domain.User;
import com.penelopec.penelopemobileapi.auth.domain.UserRepository;
import com.penelopec.penelopemobileapi.notification.config.DeepLinkProperties;
import com.penelopec.penelopemobileapi.notification.domain.DeviceToken;
import com.penelopec.penelopemobileapi.notification.domain.DeviceTokenRepository;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationPreference;
import com.penelopec.penelopemobileapi.notification.domain.NotificationPreferenceRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushSender;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import com.penelopec.penelopemobileapi.shared.core.collections.Page;
import com.penelopec.penelopemobileapi.shared.core.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationService {

  private final UserRepository users;
  private final NotificationRepository notifications;
  private final DeviceTokenRepository deviceTokens;
  private final NotificationPreferenceRepository preferences;
  private final PushSender pushSender;
  private final DeepLinkProperties deepLinkProperties;
  private final Clock clock;

  @Transactional
  public void createWelcomeNotification(Long userId, String userName) {
    NotificationPreference prefs = getOrCreatePreferences(userId);
    PushStatus pushStatus = prefs.isPushEnabled() ? PushStatus.PENDING : PushStatus.SKIPPED;

    Notification notification = Notification.createWelcome(
      userId,
      "Bem-vindo ao Penelope! 👋",
      "Oi, " + userName + "! Estamos felizes em te ter por aqui. Comece explorando imóveis incríveis.",
      pushStatus,
      clock.instant()
    );
    notifications.save(notification);

    if (pushStatus == PushStatus.PENDING) {
      sendPushAsync(notification);
    }
  }

  @Transactional
  public void createNewPropertyNotification(Long userId, Long advertisementId, String title) {
    NotificationPreference prefs = getOrCreatePreferences(userId);
    if (!prefs.isNewPropertiesEnabled()) {
      return;
    }

    PushStatus pushStatus = prefs.isPushEnabled() ? PushStatus.PENDING : PushStatus.SKIPPED;
    String deepLink = deepLinkProperties.buildAdvertisementDeepLink(advertisementId);

    Notification notification = Notification.createNewProperty(
      userId,
      "Novo imóvel disponível! 🏠",
      title,
      advertisementId,
      deepLink,
      pushStatus,
      clock.instant()
    );
    notifications.save(notification);

    if (pushStatus == PushStatus.PENDING) {
      sendPushAsync(notification);
    }
  }

  @Transactional
  public void createSuggestionNotification(Long userId, Long advertisementId, String title) {
    NotificationPreference prefs = getOrCreatePreferences(userId);
    if (!prefs.isSuggestionsEnabled()) {
      return;
    }

    PushStatus pushStatus = prefs.isPushEnabled() ? PushStatus.PENDING : PushStatus.SKIPPED;
    String deepLink = deepLinkProperties.buildAdvertisementDeepLink(advertisementId);

    Notification notification = Notification.createSuggestion(
      userId,
      "Sugestão para você ✨",
      "Encontramos um imóvel que combina com seu perfil: " + title,
      advertisementId,
      deepLink,
      pushStatus,
      clock.instant()
    );
    notifications.save(notification);

    if (pushStatus == PushStatus.PENDING) {
      sendPushAsync(notification);
    }
  }

  @Async("notificationTaskExecutor")
  void sendPushAsync(Notification notification) {
    final Long userId = notification.getUserId();
    final String title = notification.getTitle();
    final String body = notification.getBody();
    final Long notificationId = notification.getId();
    final NotificationType type = notification.getType();
    final Long advertisementId = notification.getAdvertisementId();
    final String deepLink = notification.getDeepLink();
    final Instant createdAt = notification.getCreatedAt();
    final Instant readAt = notification.getReadAt();

    final List<DeviceToken> tokens = deviceTokens.findActiveByUserId(userId);
    if (tokens.isEmpty()) {
      return;
    }

    final List<PushSender.PushMessage> messages = tokens.stream()
      .map(token -> new PushSender.PushMessage(
        token.getExpoPushToken(),
        title,
        body,
        new PushSender.PushData(
          notificationId,
          type,
          advertisementId,
          deepLink
        )
      ))
      .toList();

    final List<PushSender.PushResult> results = pushSender.sendBatch(messages);

    // Build ticket-to-token mapping for receipts
    final Map<String, String> ticketToToken = new HashMap<>();
    for (PushSender.PushResult result : results) {
      if (result.ticketId() != null && result.status() == PushSender.PushResult.Status.OK) {
        ticketToToken.put(result.ticketId(), result.token());
      }
    }

    final boolean allSent = results.stream().allMatch(r -> r.status() == PushSender.PushResult.Status.OK);
    final boolean anySent = results.stream().anyMatch(r -> r.status() == PushSender.PushResult.Status.OK);

    final String ticketId = ticketToToken.isEmpty() ? null : ticketToToken.keySet().iterator().next();
    final PushStatus newStatus = allSent ? PushStatus.SENT : (anySent ? PushStatus.SENT : PushStatus.FAILED);

    notification = Notification.restore(
      notificationId,
      userId,
      type,
      title,
      body,
      advertisementId,
      deepLink,
      newStatus,
      createdAt,
      readAt,
      ticketId
    );
    notifications.save(notification);
  }

  @Transactional(readOnly = true)
  public Page<NotificationResponse> findInbox(String email, int page, int size) {
    User user = findUser(email);
    long total = notifications.countByUserId(user.getId());
    List<Notification> items = notifications.findByUserId(user.getId(), page, size);
    List<NotificationResponse> content = items.stream()
      .map(this::toResponse)
      .toList();
    return new Page<>(content, page, size, total);
  }

  @Transactional(readOnly = true)
  public long countUnread(String email) {
    User user = findUser(email);
    return notifications.countUnreadByUserId(user.getId());
  }

  @Transactional
  public void markAsRead(String email, Long notificationId) {
    User user = findUser(email);
    Notification notification = notifications.findById(notificationId)
      .orElseThrow(() -> new NotFoundException(
        com.penelopec.penelopemobileapi.shared.core.exception.DomainError.of("NOTIFICATION_404", "Notificação não encontrada.")));

    if (!notification.getUserId().equals(user.getId())) {
      throw new NotFoundException(
        com.penelopec.penelopemobileapi.shared.core.exception.DomainError.of("NOTIFICATION_404", "Notificação não encontrada."));
    }

    notification.markAsRead(clock.instant());
    notifications.save(notification);
  }

  @Transactional
  public void markAllAsRead(String email) {
    User user = findUser(email);
    List<Notification> unread = notifications.findByUserId(user.getId(), 0, Integer.MAX_VALUE)
      .stream()
      .filter(n -> !n.isRead())
      .toList();

    for (Notification notification : unread) {
      notification.markAsRead(clock.instant());
      notifications.save(notification);
    }
  }

  @Transactional(readOnly = true)
  public NotificationPreferenceResponse getPreferences(String email) {
    User user = findUser(email);
    NotificationPreference prefs = getOrCreatePreferences(user.getId());
    return toPreferenceResponse(prefs);
  }

  @Transactional
  public NotificationPreferenceResponse updatePreferences(String email, NotificationPreferenceRequest request) {
    User user = findUser(email);
    NotificationPreference prefs = getOrCreatePreferences(user.getId());
    prefs.update(request.pushEnabled(), request.newPropertiesEnabled(), request.suggestionsEnabled(), clock.instant());
    preferences.save(prefs);
    return toPreferenceResponse(prefs);
  }

  private NotificationPreference getOrCreatePreferences(Long userId) {
    return preferences.findByUserId(userId)
      .orElseGet(() -> {
        NotificationPreference prefs = NotificationPreference.createDefault(userId, clock.instant());
        return preferences.save(prefs);
      });
  }

  private User findUser(String email) {
    return users.findByEmail(email)
      .orElseThrow(() -> new NotFoundException(AuthErrorCode.USER_NOT_FOUND.toError()));
  }

  private NotificationResponse toResponse(Notification n) {
    return new NotificationResponse(
      n.getId(),
      n.getType().name(),
      n.getTitle(),
      n.getBody(),
      n.getAdvertisementId(),
      n.getDeepLink(),
      n.getPushStatus().name(),
      n.getCreatedAt(),
      n.getReadAt()
    );
  }

  private NotificationPreferenceResponse toPreferenceResponse(NotificationPreference prefs) {
    return new NotificationPreferenceResponse(
      prefs.isPushEnabled(),
      prefs.isNewPropertiesEnabled(),
      prefs.isSuggestionsEnabled()
    );
  }

  public record NotificationResponse(
    Long id,
    String type,
    String title,
    String body,
    Long advertisementId,
    String deepLink,
    String pushStatus,
    Instant createdAt,
    Instant readAt
  ) {}

  public record NotificationPreferenceResponse(
    boolean pushEnabled,
    boolean newPropertiesEnabled,
    boolean suggestionsEnabled
  ) {}

  public record NotificationPreferenceRequest(
    boolean pushEnabled,
    boolean newPropertiesEnabled,
    boolean suggestionsEnabled
  ) {}
}