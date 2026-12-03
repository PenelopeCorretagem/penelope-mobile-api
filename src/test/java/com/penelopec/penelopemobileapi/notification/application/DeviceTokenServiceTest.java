package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.auth.domain.AccessLevel;
import com.penelopec.penelopemobileapi.auth.domain.AuthErrorCode;
import com.penelopec.penelopemobileapi.auth.domain.User;
import com.penelopec.penelopemobileapi.auth.domain.UserRepository;
import com.penelopec.penelopemobileapi.notification.domain.DeviceToken;
import com.penelopec.penelopemobileapi.notification.domain.DeviceTokenRepository;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import com.penelopec.penelopemobileapi.shared.core.exception.NotFoundException;
import com.penelopec.penelopemobileapi.shared.core.exception.ValidationException;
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

class DeviceTokenServiceTest {

  private static final Instant CURRENT_TIME = Instant.parse("2026-09-11T14:00:00Z");
  private static final Clock FIXED_CLOCK = Clock.fixed(CURRENT_TIME, ZoneOffset.UTC);

  private final UserRepository users = mock(UserRepository.class);
  private final DeviceTokenRepository deviceTokens = mock(DeviceTokenRepository.class);
  private final NotificationRepository notifications = mock(NotificationRepository.class);

  private DeviceTokenService service;

  private User testUser;

  @BeforeEach
  void setUp() {
    service = new DeviceTokenService(users, deviceTokens, notifications, FIXED_CLOCK);
    testUser = User.restore(1L, "Ana", "ana@penelope.com", null, "password", AccessLevel.CLIENTE, null, null);
  }

  @Test
  void shouldRegisterNewTokenForUser() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(deviceTokens.findByExpoPushToken("token123")).thenReturn(Optional.empty());
    when(deviceTokens.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(notifications.findPendingPushByUserId(1L)).thenReturn(List.of());

    service.registerToken("ana@penelope.com", "token123", "ios");

    verify(deviceTokens).save(any(DeviceToken.class));
  }

  @Test
  void shouldTransferTokenFromOtherUser() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    DeviceToken existingToken = DeviceToken.restore(1L, 999L, "token123", DeviceToken.Platform.IOS, true, CURRENT_TIME, CURRENT_TIME);
    when(deviceTokens.findByExpoPushToken("token123")).thenReturn(Optional.of(existingToken));
    when(deviceTokens.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(notifications.findPendingPushByUserId(1L)).thenReturn(List.of());

    service.registerToken("ana@penelope.com", "token123", "ios");

    verify(deviceTokens).deleteByExpoPushToken("token123");
    verify(deviceTokens).save(any(DeviceToken.class));
  }

  @Test
  void shouldUpdateExistingTokenForSameUser() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    DeviceToken existingToken = DeviceToken.restore(1L, 1L, "token123", DeviceToken.Platform.IOS, false, CURRENT_TIME, CURRENT_TIME);
    when(deviceTokens.findByExpoPushToken("token123")).thenReturn(Optional.of(existingToken));
    when(deviceTokens.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(notifications.findPendingPushByUserId(1L)).thenReturn(List.of());

    service.registerToken("ana@penelope.com", "token123", "ios");

    verify(deviceTokens).save(any(DeviceToken.class));
  }

  @Test
  void shouldUnregisterToken() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    DeviceToken token = DeviceToken.restore(1L, 1L, "token123", DeviceToken.Platform.IOS, true, CURRENT_TIME, CURRENT_TIME);
    when(deviceTokens.findByExpoPushToken("token123")).thenReturn(Optional.of(token));

    service.unregisterToken("ana@penelope.com", "token123");

    verify(deviceTokens).deleteByExpoPushToken("token123");
  }

  @Test
  void shouldThrowWhenUnregisteringOtherUserToken() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    DeviceToken token = DeviceToken.restore(1L, 999L, "token123", DeviceToken.Platform.IOS, true, CURRENT_TIME, CURRENT_TIME);
    when(deviceTokens.findByExpoPushToken("token123")).thenReturn(Optional.of(token));

    assertThatThrownBy(() -> service.unregisterToken("ana@penelope.com", "token123"))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("Não é permitido remover token de outro usuário");
  }

  @Test
  void shouldThrowWhenUnregisteringNonExistentToken() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(deviceTokens.findByExpoPushToken("token123")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.unregisterToken("ana@penelope.com", "token123"))
      .isInstanceOf(NotFoundException.class)
      .hasMessageContaining("Token de dispositivo não encontrado");
  }

  @Test
  void shouldGetUserTokens() {
    when(users.findByEmail("ana@penelope.com")).thenReturn(Optional.of(testUser));
    when(deviceTokens.findActiveByUserId(1L)).thenReturn(List.of(
      DeviceToken.restore(1L, 1L, "token1", DeviceToken.Platform.IOS, true, CURRENT_TIME, CURRENT_TIME),
      DeviceToken.restore(2L, 1L, "token2", DeviceToken.Platform.ANDROID, true, CURRENT_TIME, CURRENT_TIME)
    ));

    List<DeviceToken> tokens = service.getUserTokens("ana@penelope.com");

    assertThat(tokens).hasSize(2);
    assertThat(tokens.get(0).getExpoPushToken()).isEqualTo("token1");
    assertThat(tokens.get(1).getPlatform()).isEqualTo(DeviceToken.Platform.ANDROID);
  }
}