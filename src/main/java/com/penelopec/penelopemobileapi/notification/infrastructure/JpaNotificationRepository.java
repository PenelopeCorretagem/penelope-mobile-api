package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import com.penelopec.penelopemobileapi.notification.infrastructure.NotificationJpaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaNotificationRepository implements NotificationRepository {

  private final SpringNotificationRepository springRepository;
  private final SpringNotificationEntityRepository notificationEntityRepository;
  private final NotificationMapper mapper;

  @Override
  public Optional<Notification> findById(Long id) {
    return springRepository.findById(id).map(mapper::toDomain);
  }

  @Override
  public List<Notification> findByUserId(Long userId, int page, int size) {
    Pageable pageable = PageRequest.of(page, size);
    return springRepository.findInboxByUserId(userId, pageable).stream()
      .map(mapper::toDomain)
      .toList();
  }

  @Override
  public long countByUserId(Long userId) {
    return springRepository.countByUserId(userId);
  }

  @Override
  public long countUnreadByUserId(Long userId) {
    return springRepository.countUnreadByUserId(userId);
  }

  @Override
  public List<Notification> findPendingPushByUserId(Long userId) {
    return springRepository.findPendingPushByUserId(userId).stream()
      .map(mapper::toDomain)
      .toList();
  }

  @Override
  public List<Notification> findByUserIdAndTypeAndCreatedAtAfter(Long userId, NotificationType type, Instant since) {
    NotificationJpaEntity.Type jpaType = switch (type) {
      case WELCOME -> NotificationJpaEntity.Type.WELCOME;
      case NEW_PROPERTY -> NotificationJpaEntity.Type.NEW_PROPERTY;
      case SUGGESTION -> NotificationJpaEntity.Type.SUGGESTION;
    };
    return springRepository.findByUserIdAndTypeAndCreatedAtAfter(userId, jpaType, since).stream()
      .map(mapper::toDomain)
      .toList();
  }

  @Override
  public long countByUserIdAndTypeAndCreatedAtAfter(Long userId, NotificationType type, Instant since) {
    NotificationJpaEntity.Type jpaType = switch (type) {
      case WELCOME -> NotificationJpaEntity.Type.WELCOME;
      case NEW_PROPERTY -> NotificationJpaEntity.Type.NEW_PROPERTY;
      case SUGGESTION -> NotificationJpaEntity.Type.SUGGESTION;
    };
    return springRepository.countByUserIdAndTypeAndCreatedAtAfter(userId, jpaType, since);
  }

  @Override
  public List<Notification> findPendingPushForReceipts(Instant since) {
    return springRepository.findPendingPushForReceipts(since).stream()
      .map(mapper::toDomain)
      .toList();
  }

  @Override
  public List<Notification> findByTypeAndCreatedAtAfter(NotificationType type, Instant since) {
    NotificationJpaEntity.Type jpaType = switch (type) {
      case WELCOME -> NotificationJpaEntity.Type.WELCOME;
      case NEW_PROPERTY -> NotificationJpaEntity.Type.NEW_PROPERTY;
      case SUGGESTION -> NotificationJpaEntity.Type.SUGGESTION;
    };
    return springRepository.findByTypeAndCreatedAtAfter(jpaType, since).stream()
      .map(mapper::toDomain)
      .toList();
  }

  @Override
  public List<Notification> findByTypeAndAdvertisementIds(NotificationType type, List<Long> advertisementIds) {
    NotificationJpaEntity.Type jpaType = switch (type) {
      case WELCOME -> NotificationJpaEntity.Type.WELCOME;
      case NEW_PROPERTY -> NotificationJpaEntity.Type.NEW_PROPERTY;
      case SUGGESTION -> NotificationJpaEntity.Type.SUGGESTION;
    };
    return springRepository.findByTypeAndAdvertisementIds(jpaType, advertisementIds).stream()
      .map(mapper::toDomain)
      .toList();
  }

  @Override
  public Notification save(Notification notification) {
    if (notification.getId() == null) {
      NotificationJpaEntity notificationEntity = mapper.toNotificationEntity(notification);
      notificationEntity = notificationEntityRepository.save(notificationEntity);

      UserNotificationJpaEntity userNotificationEntity = mapper.toUserNotificationEntity(notification, notificationEntity);
      userNotificationEntity = springRepository.save(userNotificationEntity);

      return mapper.toDomain(userNotificationEntity);
    } else {
      return springRepository.findForUpdateByNotificationIdAndUserId(notification.getId(), notification.getUserId())
        .map(existing -> {
          if (notification.getReadAt() != null) {
            existing.setReadAt(notification.getReadAt());
          }
          existing.setPushStatus(mapPushStatus(notification.getPushStatus()));
          existing.setPushTicketId(notification.getPushTicketId());
          return mapper.toDomain(springRepository.save(existing));
        })
        .orElseThrow(() -> new IllegalArgumentException("Notification not found: " + notification.getId()));
    }
  }

  private UserNotificationJpaEntity.PushStatus mapPushStatus(PushStatus status) {
    return switch (status) {
      case PENDING -> UserNotificationJpaEntity.PushStatus.PENDING;
      case SENT -> UserNotificationJpaEntity.PushStatus.SENT;
      case FAILED -> UserNotificationJpaEntity.PushStatus.FAILED;
      case SKIPPED -> UserNotificationJpaEntity.PushStatus.SKIPPED;
    };
  }
}