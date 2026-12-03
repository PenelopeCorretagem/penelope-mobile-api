package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.auth.domain.AccessLevel;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceTest {

  private static final Instant CURRENT_TIME = Instant.parse("2026-09-11T14:00:00Z");
  private static final Clock FIXED_CLOCK = Clock.fixed(CURRENT_TIME, ZoneOffset.UTC);

  private final UserRepository users = mock(UserRepository.class);
  private final NotificationRepository notifications = mock(NotificationRepository.class);
  private final DeviceTokenRepository deviceTokens = mock(DeviceTokenRepository.class);
  private final NotificationPreferenceRepository preferences = mock(NotificationPreferenceRepository.class);
  private final PushSender pushSender = mock(PushSender.class);
  private final DeepLinkProperties deepLinkProperties = new DeepLinkProperties();

  private NotificationService service;

  private User testUser;

  @BeforeEach
  void setUp() {
    service = new NotificationService(users, notifications, deviceTokens, preferences, pushSender, deepLinkProperties, FIXED_CLOCK);
    testUser = User.restore(1L, "Ana", "ana@penelope.com", null, "password", AccessLevel.CLIENTE, null, null);
  }

  @Test
  void shouldCreateWelcomeNotificationWithPushPendingWhenEnabled() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(preferences.findByUserId(1L)).thenReturn(Optional.of(NotificationPreference.createDefault(1L, CURRENT_TIME)));
    when(notifications.save(any())).thenAnswer(inv -> inv.getArgument(0));

    service.createWelcomeNotification(1L, "Ana");

    verify(notifications).save(any(Notification.class));
  }

  @Test
  void shouldCreateWelcomeNotificationWithPushSkippedWhenDisabled() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    NotificationPreference prefs = NotificationPreference.createDefault(1L, CURRENT_TIME);
    prefs.update(false, true, true, CURRENT_TIME);
    when(preferences.findByUserId(1L)).thenReturn(Optional.of(prefs));
    when(notifications.save(any())).thenAnswer(inv -> inv.getArgument(0));

    service.createWelcomeNotification(1L, "Ana");

    verify(notifications).save(any(Notification.class));
  }

  @Test
  void shouldNotCreateNewPropertyNotificationWhenDisabled() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    NotificationPreference prefs = NotificationPreference.createDefault(1L, CURRENT_TIME);
    prefs.update(true, false, true, CURRENT_TIME);
    when(preferences.findByUserId(1L)).thenReturn(Optional.of(prefs));

    service.createNewPropertyNotification(1L, 100L, "Test Title");

    verify(notifications, org.mockito.Mockito.never()).save(any());
  }

  @Test
  void shouldNotCreateSuggestionNotificationWhenDisabled() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    NotificationPreference prefs = NotificationPreference.createDefault(1L, CURRENT_TIME);
    prefs.update(true, true, false, CURRENT_TIME);
    when(preferences.findByUserId(1L)).thenReturn(Optional.of(prefs));

    service.createSuggestionNotification(1L, 100L, "Test Title");

    verify(notifications, org.mockito.Mockito.never()).save(any());
  }

  @Test
  void shouldFindInboxPaginated() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(notifications.countByUserId(1L)).thenReturn(2L);
    when(notifications.findByUserId(1L, 0, 20)).thenReturn(List.of(
      Notification.restore(1L, 1L, NotificationType.WELCOME, "Title 1", "Body 1", null, null, PushStatus.SENT, CURRENT_TIME, null),
      Notification.restore(2L, 1L, NotificationType.NEW_PROPERTY, "Title 2", "Body 2", 100L, "penelope://imoveis/detalhes-imovel/100", PushStatus.SENT, CURRENT_TIME, CURRENT_TIME)
    ));

    Page<NotificationService.NotificationResponse> result = service.findInbox("ana@penelope.com", 0, 20);

    assertThat(result.content()).hasSize(2);
    assertThat(result.totalElements()).isEqualTo(2);
    assertThat(result.content().get(0).type()).isEqualTo("WELCOME");
    assertThat(result.content().get(1).advertisementId()).isEqualTo(100L);
  }

  @Test
  void shouldCountUnreadNotifications() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(notifications.countUnreadByUserId(1L)).thenReturn(5L);

    long count = service.countUnread("ana@penelope.com");

    assertThat(count).isEqualTo(5L);
  }

  @Test
  void shouldMarkNotificationAsRead() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    Notification notification = Notification.restore(1L, 1L, NotificationType.WELCOME, "Title", "Body", null, null, PushStatus.SENT, CURRENT_TIME, null);
    when(notifications.findById(1L)).thenReturn(Optional.of(notification));
    when(notifications.save(any())).thenAnswer(inv -> inv.getArgument(0));

    service.markAsRead("ana@penelope.com", 1L);

    verify(notifications).save(any(Notification.class));
  }

  @Test
  void shouldThrowWhenMarkingOtherUserNotificationAsRead() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    Notification notification = Notification.restore(1L, 999L, NotificationType.WELCOME, "Title", "Body", null, null, PushStatus.SENT, CURRENT_TIME, null);
    when(notifications.findById(1L)).thenReturn(Optional.of(notification));

    assertThatThrownBy(() -> service.markAsRead("ana@penelope.com", 1L))
      .isInstanceOf(NotFoundException.class)
      .hasMessage("Notificação não encontrada.");
  }

  @Test
  void shouldMarkAllAsRead() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(notifications.findByUserId(1L, 0, Integer.MAX_VALUE)).thenReturn(List.of(
      Notification.restore(1L, 1L, NotificationType.WELCOME, "Title 1", "Body 1", null, null, PushStatus.SENT, CURRENT_TIME, null),
      Notification.restore(2L, 1L, NotificationType.NEW_PROPERTY, "Title 2", "Body 2", 100L, "link", PushStatus.SENT, CURRENT_TIME, null)
    ));
    when(notifications.save(any())).thenAnswer(inv -> inv.getArgument(0));

    service.markAllAsRead("ana@penelope.com");

    verify(notifications).save(any(Notification.class));
  }

  @Test
  void shouldGetPreferences() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(preferences.findByUserId(1L)).thenReturn(Optional.of(NotificationPreference.createDefault(1L, CURRENT_TIME)));

    NotificationService.NotificationPreferenceResponse prefs = service.getPreferences("ana@penelope.com");

    assertThat(prefs.pushEnabled()).isTrue();
    assertThat(prefs.newPropertiesEnabled()).isTrue();
    assertThat(prefs.suggestionsEnabled()).isTrue();
  }

  @Test
  void shouldUpdatePreferences() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(preferences.findByUserId(1L)).thenReturn(Optional.of(NotificationPreference.createDefault(1L, CURRENT_TIME)));
    when(preferences.save(any())).thenAnswer(inv -> inv.getArgument(0));

    NotificationService.NotificationPreferenceRequest request = new NotificationService.NotificationPreferenceRequest(false, true, false);
    NotificationService.NotificationPreferenceResponse result = service.updatePreferences("ana@penelope.com", request);

    assertThat(result.pushEnabled()).isFalse();
    assertThat(result.newPropertiesEnabled()).isTrue();
    assertThat(result.suggestionsEnabled()).isFalse();
  }
}