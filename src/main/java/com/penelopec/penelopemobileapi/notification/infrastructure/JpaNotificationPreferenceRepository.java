package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.notification.domain.NotificationPreference;
import com.penelopec.penelopemobileapi.notification.domain.NotificationPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaNotificationPreferenceRepository implements NotificationPreferenceRepository {

  private final SpringNotificationPreferenceRepository springRepository;
  private final NotificationMapper mapper;

  @Override
  public Optional<NotificationPreference> findByUserId(Long userId) {
    return springRepository.findByUserId(userId).map(mapper::toDomain);
  }

  @Override
  public NotificationPreference save(NotificationPreference preference) {
    if (springRepository.findByUserId(preference.getUserId()).isEmpty()) {
      return mapper.toDomain(springRepository.save(mapper.toEntity(preference)));
    } else {
      return springRepository.findByUserId(preference.getUserId())
        .map(entity -> {
          mapper.updateEntity(entity, preference);
          return mapper.toDomain(springRepository.save(entity));
        })
        .orElseThrow(() -> new IllegalArgumentException("NotificationPreference not found for user: " + preference.getUserId()));
    }
  }
}