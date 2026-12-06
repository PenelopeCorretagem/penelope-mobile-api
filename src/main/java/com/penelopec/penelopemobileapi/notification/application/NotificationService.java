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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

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
  private final ApplicationEventPublisher eventPublisher;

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
    Notification saved = notifications.save(notification);

    if (pushStatus == PushStatus.PENDING) {
      requestPush(saved);
    }
  }

  @Transactional
  public boolean createNewPropertyNotification(Long userId, Long advertisementId, String title) {
    return createNewPropertyNotification(
      userId,
      List.of(advertisementId),
      "Novo imóvel disponível! 🏠",
      title
    );
  }

  @Transactional
  public boolean createNewPropertyNotification(Long userId, List<Long> advertisementIds) {
    if (advertisementIds == null || advertisementIds.isEmpty()) {
      throw new IllegalArgumentException("At least one advertisement is required");
    }

    List<Long> uniqueAdvertisementIds = advertisementIds.stream()
      .filter(Objects::nonNull)
      .distinct()
      .sorted()
      .toList();
    if (uniqueAdvertisementIds.isEmpty()) {
      throw new IllegalArgumentException("At least one advertisement is required");
    }

    int count = uniqueAdvertisementIds.size();
    String title = count == 1
      ? "1 novo imóvel para você!"
      : count + " novos imóveis para você!";
    String body = count == 1
      ? "Encontramos 1 imóvel compatível com suas preferências. Confira a novidade!"
      : "Encontramos " + count + " imóveis compatíveis com suas preferências. Confira as novidades!";
    return createNewPropertyNotification(userId, uniqueAdvertisementIds, title, body);
  }

  private boolean createNewPropertyNotification(
    Long userId,
    List<Long> advertisementIds,
    String title,
    String body
  ) {
    NotificationPreference prefs = getOrCreatePreferences(userId);
    if (!prefs.isNewPropertiesEnabled()) {
      return false;
    }

    PushStatus pushStatus = prefs.isPushEnabled() ? PushStatus.PENDING : PushStatus.SKIPPED;
    String deepLink = deepLinkProperties.buildAdvertisementDeepLink(advertisementIds.get(0));

    Notification notification = Notification.createNewProperties(
      userId,
      advertisementIds,
      title,
      body,
      deepLink,
      pushStatus,
      clock.instant()
    );
    Notification saved = notifications.save(notification);

    if (pushStatus == PushStatus.PENDING) {
      requestPush(saved);
    }
    return true;
  }

  @Transactional
  public boolean createSuggestionNotification(Long userId, Long advertisementId, String title) {
    NotificationPreference prefs = getOrCreatePreferences(userId);
    if (!prefs.isSuggestionsEnabled()) {
      return false;
    }

    PushStatus pushStatus = prefs.isPushEnabled() ? PushStatus.PENDING : PushStatus.SKIPPED;
    String deepLink = deepLinkProperties.buildAdvertisementDeepLink(advertisementId);

    Notification notification = Notification.createSuggestion(
      userId,
      "Sugestão baseada nos seus favoritos ✨",
      "Encontramos um imóvel parecido com os que você favoritou: " + title,
      advertisementId,
      deepLink,
      pushStatus,
      clock.instant()
    );
    Notification saved = notifications.save(notification);

    if (pushStatus == PushStatus.PENDING) {
      requestPush(saved);
    }
    return true;
  }

  @Async("notificationTaskExecutor")
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void sendPushAsync(PushRequestedEvent event) {
    Notification notification = event.notification();
    NotificationPreference prefs = preferences.findByUserId(notification.getUserId()).orElse(null);
    if (prefs == null || !prefs.isPushEnabled()) {
      notifications.save(withPushState(notification, PushStatus.SKIPPED, null));
      return;
    }

    final Long userId = notification.getUserId();
    final String title = notification.getTitle();
    final String body = notification.getBody();
    final Long notificationId = notification.getId();
    final NotificationType type = notification.getType();
    final Long advertisementId = notification.getAdvertisementId();
    final List<Long> advertisementIds = notification.getAdvertisementIds();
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
          advertisementIds,
          advertisementIds.size(),
          deepLink
        )
      ))
      .toList();

    final List<PushSender.PushResult> results = pushSender.sendBatch(messages);

    final boolean anySent = results.stream().anyMatch(r -> r.status() == PushSender.PushResult.Status.OK);
    final String ticketId = results.stream()
      .filter(result -> result.status() == PushSender.PushResult.Status.OK)
      .map(PushSender.PushResult::ticketId)
      .filter(java.util.Objects::nonNull)
      .findFirst()
      .orElse(null);
    final PushStatus newStatus = anySent ? PushStatus.SENT : PushStatus.FAILED;

    notifications.save(Notification.restore(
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
    ));
  }

  @Transactional
  public void sendPendingPushNotifications(Long userId) {
    NotificationPreference prefs = getOrCreatePreferences(userId);
    List<Notification> pending = notifications.findPendingPushByUserId(userId);
    for (Notification notification : pending) {
      if (prefs.isPushEnabled()) {
        requestPush(notification);
      } else {
        notifications.save(withPushState(notification, PushStatus.SKIPPED, notification.getPushTicketId()));
      }
    }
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

  @Transactional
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
    if (!request.pushEnabled()) {
      notifications.findPendingPushByUserId(user.getId()).forEach(notification ->
        notifications.save(withPushState(notification, PushStatus.SKIPPED, notification.getPushTicketId()))
      );
    }
    return toPreferenceResponse(prefs);
  }

  private void requestPush(Notification notification) {
    eventPublisher.publishEvent(new PushRequestedEvent(notification));
  }

  private Notification withPushState(Notification notification, PushStatus status, String ticketId) {
    return Notification.restore(
      notification.getId(),
      notification.getUserId(),
      notification.getType(),
      notification.getTitle(),
      notification.getBody(),
      notification.getAdvertisementId(),
      notification.getDeepLink(),
      status,
      notification.getCreatedAt(),
      notification.getReadAt(),
      ticketId
    );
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
      n.getAdvertisementIds(),
      n.getAdvertisementIds().size(),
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
    List<Long> advertisementIds,
    int advertisementCount,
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

  public record PushRequestedEvent(Notification notification) {}
}