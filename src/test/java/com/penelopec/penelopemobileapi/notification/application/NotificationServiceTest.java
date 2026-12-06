package com.penelopec.penelopemobileapi.notification.application;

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
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.argThat;

class NotificationServiceTest {

  private static final Long USER_ID = 7L;
  private static final Instant CURRENT_TIME = Instant.parse("2026-12-04T22:00:00Z");

  private final UserRepository users = mock(UserRepository.class);
  private final NotificationRepository notifications = mock(NotificationRepository.class);
  private final DeviceTokenRepository deviceTokens = mock(DeviceTokenRepository.class);
  private final NotificationPreferenceRepository preferences = mock(NotificationPreferenceRepository.class);
  private final PushSender pushSender = mock(PushSender.class);
  private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
  private final NotificationService service = new NotificationService(
    users,
    notifications,
    deviceTokens,
    preferences,
    pushSender,
    new DeepLinkProperties(),
    Clock.fixed(CURRENT_TIME, ZoneOffset.UTC),
    eventPublisher
  );

  @Test
  void shouldSaveInInboxWithoutPushWhenPushPreferenceIsDisabled() {
    when(preferences.findByUserId(USER_ID)).thenReturn(Optional.of(preference(false, true)));
    when(notifications.save(any())).thenAnswer(invocation -> persisted(invocation.getArgument(0)));

    boolean created = service.createNewPropertyNotification(USER_ID, 20L, "Novo imóvel em São Paulo!");

    assertThat(created).isTrue();
    ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
    verify(notifications).save(saved.capture());
    assertThat(saved.getValue().getPushStatus()).isEqualTo(PushStatus.SKIPPED);
    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  void shouldNotCreateNewPropertyNotificationWhenCategoryIsDisabled() {
    when(preferences.findByUserId(USER_ID)).thenReturn(Optional.of(preference(true, false)));

    boolean created = service.createNewPropertyNotification(USER_ID, 20L, "Novo imóvel em São Paulo!");

    assertThat(created).isFalse();
    verify(notifications, never()).save(any());
    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  void shouldSaveOneGroupedNotificationWithAllPropertyIdsAndCountInTheMessage() {
    when(preferences.findByUserId(USER_ID)).thenReturn(Optional.of(preference(true, true)));
    when(notifications.save(any())).thenAnswer(invocation -> persisted(invocation.getArgument(0)));

    service.createNewPropertyNotification(USER_ID, List.of(23L, 20L, 22L, 21L));

    ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
    verify(notifications).save(saved.capture());
    assertThat(saved.getValue().getTitle()).isEqualTo("4 novos imóveis para você!");
    assertThat(saved.getValue().getBody())
      .isEqualTo("Encontramos 4 imóveis compatíveis com suas preferências. Confira as novidades!");
    assertThat(saved.getValue().getAdvertisementIds()).containsExactly(20L, 21L, 22L, 23L);
    assertThat(saved.getValue().getAdvertisementId()).isEqualTo(20L);
  }

  @Test
  void shouldPublishPushRequestWithThePersistedNotificationId() {
    when(preferences.findByUserId(USER_ID)).thenReturn(Optional.of(preference(true, true)));
    when(notifications.save(any())).thenAnswer(invocation -> persisted(invocation.getArgument(0)));

    service.createNewPropertyNotification(USER_ID, 20L, "Novo imóvel em São Paulo!");

    ArgumentCaptor<Object> published = ArgumentCaptor.forClass(Object.class);
    verify(eventPublisher).publishEvent(published.capture());
    assertThat(published.getValue()).isInstanceOf(NotificationService.PushRequestedEvent.class);
    Notification savedNotification = ((NotificationService.PushRequestedEvent) published.getValue()).notification();
    assertThat(savedNotification.getId()).isEqualTo(100L);
    assertThat(savedNotification.getPushStatus()).isEqualTo(PushStatus.PENDING);
  }

  @Test
  void shouldMarkPushSentOnlyAfterExpoAcceptsItAndPersistTheTicket() {
    Notification pending = notification(100L, PushStatus.PENDING);
    DeviceToken token = DeviceToken.create(USER_ID, "expo-token", DeviceToken.Platform.IOS, CURRENT_TIME);
    when(preferences.findByUserId(USER_ID)).thenReturn(Optional.of(preference(true, true)));
    when(deviceTokens.findActiveByUserId(USER_ID)).thenReturn(List.of(token));
    when(pushSender.sendBatch(anyList())).thenReturn(List.of(new PushSender.PushResult(
      "expo-ticket",
      "expo-token",
      PushSender.PushResult.Status.OK,
      null,
      null
    )));

    service.sendPushAsync(new NotificationService.PushRequestedEvent(pending));

    ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
    verify(notifications).save(saved.capture());
    assertThat(saved.getValue().getId()).isEqualTo(100L);
    assertThat(saved.getValue().getPushStatus()).isEqualTo(PushStatus.SENT);
    assertThat(saved.getValue().getPushTicketId()).isEqualTo("expo-ticket");
  }

  @Test
  void shouldIncludeGroupedPropertyReferencesAndCountInPushData() {
    Notification grouped = Notification.restoreWithAdvertisementIds(
      100L,
      USER_ID,
      NotificationType.NEW_PROPERTY,
      "4 novos imóveis para você!",
      "Encontramos 4 imóveis compatíveis com suas preferências. Confira as novidades!",
      20L,
      List.of(20L, 21L, 22L, 23L),
      null,
      PushStatus.PENDING,
      CURRENT_TIME,
      null,
      null
    );
    DeviceToken token = DeviceToken.create(USER_ID, "expo-token", DeviceToken.Platform.IOS, CURRENT_TIME);
    when(preferences.findByUserId(USER_ID)).thenReturn(Optional.of(preference(true, true)));
    when(deviceTokens.findActiveByUserId(USER_ID)).thenReturn(List.of(token));
    when(pushSender.sendBatch(anyList())).thenReturn(List.of(new PushSender.PushResult(
      "expo-ticket",
      "expo-token",
      PushSender.PushResult.Status.OK,
      null,
      null
    )));

    service.sendPushAsync(new NotificationService.PushRequestedEvent(grouped));

    verify(pushSender).sendBatch(argThat(messages -> {
      PushSender.PushData data = messages.get(0).data();
      return data.notificationId().equals(100L)
        && data.type() == NotificationType.NEW_PROPERTY
        && data.advertisementCount() == 4
        && data.advertisementIds().equals(List.of(20L, 21L, 22L, 23L));
    }));
  }

  @Test
  void shouldNotSendQueuedPushAfterUserDisablesPush() {
    Notification pending = notification(100L, PushStatus.PENDING);
    when(preferences.findByUserId(USER_ID)).thenReturn(Optional.of(preference(false, true)));

    service.sendPushAsync(new NotificationService.PushRequestedEvent(pending));

    ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
    verify(notifications).save(saved.capture());
    assertThat(saved.getValue().getPushStatus()).isEqualTo(PushStatus.SKIPPED);
    verify(pushSender, never()).sendBatch(anyList());
  }

  @Test
  void shouldQueuePendingPushInsteadOfMarkingItSentWhenTokenIsRegistered() {
    Notification pending = notification(100L, PushStatus.PENDING);
    when(preferences.findByUserId(USER_ID)).thenReturn(Optional.of(preference(true, true)));
    when(notifications.findPendingPushByUserId(USER_ID)).thenReturn(List.of(pending));

    service.sendPendingPushNotifications(USER_ID);

    ArgumentCaptor<Object> published = ArgumentCaptor.forClass(Object.class);
    verify(eventPublisher).publishEvent(published.capture());
    assertThat(published.getValue()).isInstanceOf(NotificationService.PushRequestedEvent.class);
    verify(notifications, never()).save(any());
  }

  private NotificationPreference preference(boolean pushEnabled, boolean newPropertiesEnabled) {
    return NotificationPreference.restore(USER_ID, pushEnabled, newPropertiesEnabled, true, CURRENT_TIME);
  }

  private Notification persisted(Notification notification) {
    return Notification.restoreWithAdvertisementIds(
      100L,
      notification.getUserId(),
      notification.getType(),
      notification.getTitle(),
      notification.getBody(),
      notification.getAdvertisementId(),
      notification.getAdvertisementIds(),
      notification.getDeepLink(),
      notification.getPushStatus(),
      notification.getCreatedAt(),
      notification.getReadAt(),
      notification.getPushTicketId()
    );
  }

  private Notification notification(Long id, PushStatus status) {
    return Notification.restore(
      id,
      USER_ID,
      NotificationType.NEW_PROPERTY,
      "Novo imóvel disponível",
      "Novo imóvel em São Paulo",
      20L,
      "penelope://imoveis/detalhes-imovel/20",
      status,
      CURRENT_TIME,
      null
    );
  }
}
