package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.auth.domain.AuthErrorCode;
import com.penelopec.penelopemobileapi.auth.domain.User;
import com.penelopec.penelopemobileapi.auth.domain.UserRepository;
import com.penelopec.penelopemobileapi.notification.domain.DeviceToken;
import com.penelopec.penelopemobileapi.notification.domain.DeviceTokenRepository;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import com.penelopec.penelopemobileapi.shared.core.exception.NotFoundException;
import com.penelopec.penelopemobileapi.shared.core.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DeviceTokenService {

  private final UserRepository users;
  private final DeviceTokenRepository deviceTokens;
  private final NotificationRepository notifications;
  private final Clock clock;

  @Transactional
  public void registerToken(String email, String expoPushToken, String platform) {
    User user = findUser(email);
    DeviceToken.Platform parsedPlatform = parsePlatform(platform);

    DeviceToken existingToken = deviceTokens.findByExpoPushToken(expoPushToken).orElse(null);

    if (existingToken != null) {
      if (!existingToken.getUserId().equals(user.getId())) {
        deviceTokens.deleteByExpoPushToken(expoPushToken);
        DeviceToken newToken = DeviceToken.create(user.getId(), expoPushToken, parsedPlatform, clock.instant());
        deviceTokens.save(newToken);
        sendPendingNotifications(user.getId());
      } else {
        existingToken.markActive(clock.instant());
        deviceTokens.save(existingToken);
        sendPendingNotifications(user.getId());
      }
    } else {
      DeviceToken newToken = DeviceToken.create(user.getId(), expoPushToken, parsedPlatform, clock.instant());
      deviceTokens.save(newToken);
      sendPendingNotifications(user.getId());
    }
  }

  @Transactional
  public void unregisterToken(String email, String expoPushToken) {
    User user = findUser(email);
    DeviceToken token = deviceTokens.findByExpoPushToken(expoPushToken)
      .orElseThrow(() -> new NotFoundException(
        com.penelopec.penelopemobileapi.shared.core.exception.DomainError.of("DEVICE_TOKEN_404", "Token de dispositivo não encontrado.")));

    if (!token.getUserId().equals(user.getId())) {
      throw new ValidationException(
        com.penelopec.penelopemobileapi.shared.core.exception.DomainError.of("DEVICE_TOKEN_FORBIDDEN", "Não é permitido remover token de outro usuário."));
    }

    deviceTokens.deleteByExpoPushToken(expoPushToken);
  }

  @Transactional(readOnly = true)
  public List<DeviceToken> getUserTokens(String email) {
    User user = findUser(email);
    return deviceTokens.findActiveByUserId(user.getId());
  }

  private void sendPendingNotifications(Long userId) {
    List<Notification> pending = notifications.findPendingPushByUserId(userId);
    for (Notification notification : pending) {
      if (notification.getPushStatus() == PushStatus.PENDING) {
        notification = Notification.restore(
          notification.getId(),
          notification.getUserId(),
          notification.getType(),
          notification.getTitle(),
          notification.getBody(),
          notification.getAdvertisementId(),
          notification.getDeepLink(),
          PushStatus.SENT,
          notification.getCreatedAt(),
          notification.getReadAt()
        );
        notifications.save(notification);
      }
    }
  }

  private User findUser(String email) {
    return users.findByEmail(email)
      .orElseThrow(() -> new NotFoundException(AuthErrorCode.USER_NOT_FOUND.toError()));
  }

  private DeviceToken.Platform parsePlatform(String platform) {
    return switch (platform.toLowerCase()) {
      case "ios" -> DeviceToken.Platform.IOS;
      case "android" -> DeviceToken.Platform.ANDROID;
      default -> throw new ValidationException(
        com.penelopec.penelopemobileapi.shared.core.exception.DomainError.of("INVALID_PLATFORM", "Plataforma inválida: " + platform));
    };
  }
}