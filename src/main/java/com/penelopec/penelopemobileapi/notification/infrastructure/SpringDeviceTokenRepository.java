package com.penelopec.penelopemobileapi.notification.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDeviceTokenRepository extends JpaRepository<DeviceTokenJpaEntity, Long> {
  Optional<DeviceTokenJpaEntity> findByExpoPushToken(@Param("token") String expoPushToken);
  Optional<DeviceTokenJpaEntity> findByUserIdAndExpoPushToken(@Param("userId") Long userId, @Param("token") String expoPushToken);
  List<DeviceTokenJpaEntity> findByUserIdAndActiveTrue(@Param("userId") Long userId);
  List<DeviceTokenJpaEntity> findByActiveTrue();
}