package com.penelopec.penelopemobileapi.notification.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SpringNotificationPreferenceRepository extends JpaRepository<NotificationPreferenceJpaEntity, Long> {
  Optional<NotificationPreferenceJpaEntity> findByUserId(@Param("userId") Long userId);
}