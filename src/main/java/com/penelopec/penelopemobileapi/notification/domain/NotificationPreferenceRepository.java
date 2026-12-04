package com.penelopec.penelopemobileapi.notification.domain;

import java.util.Optional;

public interface NotificationPreferenceRepository {
  Optional<NotificationPreference> findByUserId(Long userId);
  NotificationPreference save(NotificationPreference preference);
}