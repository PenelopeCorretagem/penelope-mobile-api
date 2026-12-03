package com.penelopec.penelopemobileapi.notification.domain;

import java.util.List;
import java.util.Optional;

public interface DeviceTokenRepository {
  Optional<DeviceToken> findByExpoPushToken(String expoPushToken);
  Optional<DeviceToken> findByUserIdAndExpoPushToken(Long userId, String expoPushToken);
  List<DeviceToken> findActiveByUserId(Long userId);
  List<DeviceToken> findAllActive();
  DeviceToken save(DeviceToken deviceToken);
  void deleteByExpoPushToken(String expoPushToken);
}