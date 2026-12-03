package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.notification.domain.DeviceToken;
import com.penelopec.penelopemobileapi.notification.domain.DeviceTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaDeviceTokenRepository implements DeviceTokenRepository {

  private final SpringDeviceTokenRepository springRepository;
  private final NotificationMapper mapper;

  @Override
  public Optional<DeviceToken> findByExpoPushToken(String expoPushToken) {
    return springRepository.findByExpoPushToken(expoPushToken).map(mapper::toDomain);
  }

  @Override
  public Optional<DeviceToken> findByUserIdAndExpoPushToken(Long userId, String expoPushToken) {
    return springRepository.findByUserIdAndExpoPushToken(userId, expoPushToken).map(mapper::toDomain);
  }

  @Override
  public List<DeviceToken> findActiveByUserId(Long userId) {
    return springRepository.findByUserIdAndActiveTrue(userId).stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<DeviceToken> findAllActive() {
    return springRepository.findByActiveTrue().stream().map(mapper::toDomain).toList();
  }

  @Override
  public DeviceToken save(DeviceToken deviceToken) {
    if (deviceToken.getId() == null) {
      DeviceTokenJpaEntity entity = mapper.toEntity(deviceToken);
      return mapper.toDomain(springRepository.save(entity));
    } else {
      return springRepository.findById(deviceToken.getId())
        .map(entity -> {
          mapper.updateEntity(entity, deviceToken);
          return mapper.toDomain(springRepository.save(entity));
        })
        .orElseThrow(() -> new IllegalArgumentException("DeviceToken not found: " + deviceToken.getId()));
    }
  }

  @Override
  public void deleteByExpoPushToken(String expoPushToken) {
    springRepository.findByExpoPushToken(expoPushToken)
      .ifPresent(springRepository::delete);
  }
}