package com.penelopec.penelopemobileapi.notification.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringNotificationEntityRepository extends JpaRepository<NotificationJpaEntity, Long> {
}