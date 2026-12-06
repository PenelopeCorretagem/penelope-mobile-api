package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.notification.domain.DeviceToken;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationPreference;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;

@Component
public class NotificationMapper {

  public DeviceToken toDomain(DeviceTokenJpaEntity entity) {
    if (entity == null) return null;
    return DeviceToken.restore(
      entity.getId(),
      entity.getUserId(),
      entity.getExpoPushToken(),
      entity.getPlatform() == DeviceTokenJpaEntity.Platform.IOS ? DeviceToken.Platform.IOS : DeviceToken.Platform.ANDROID,
      entity.isActive(),
      entity.getCreatedAt(),
      entity.getLastSeenAt()
    );
  }

  public DeviceTokenJpaEntity toEntity(DeviceToken domain) {
    if (domain == null) return null;
    DeviceTokenJpaEntity entity = new DeviceTokenJpaEntity();
    entity.setId(domain.getId());
    entity.setUserId(domain.getUserId());
    entity.setExpoPushToken(domain.getExpoPushToken());
    entity.setPlatform(domain.getPlatform() == DeviceToken.Platform.IOS ? DeviceTokenJpaEntity.Platform.IOS : DeviceTokenJpaEntity.Platform.ANDROID);
    entity.setActive(domain.isActive());
    entity.setLastSeenAt(domain.getLastSeenAt());
    return entity;
  }

  public void updateEntity(DeviceTokenJpaEntity entity, DeviceToken domain) {
    entity.setActive(domain.isActive());
    entity.setLastSeenAt(domain.getLastSeenAt());
  }

  public Notification toDomain(UserNotificationJpaEntity userNotification) {
    if (userNotification == null || userNotification.getNotification() == null) return null;
    var n = userNotification.getNotification();
    LinkedHashSet<Long> advertisementIds = new LinkedHashSet<>(n.getAdvertisementIds());
    if (n.getAdvertisementId() != null) {
      advertisementIds.add(n.getAdvertisementId());
    }
    return Notification.restoreWithAdvertisementIds(
      n.getId(),
      userNotification.getUserId(),
      mapType(n.getType()),
      n.getTitle(),
      n.getMessage(),
      n.getAdvertisementId(),
      advertisementIds.stream().sorted().toList(),
      n.getDeepLink(),
      mapPushStatus(userNotification.getPushStatus()),
      userNotification.getCreatedAt(),
      userNotification.getReadAt(),
      userNotification.getPushTicketId()
    );
  }

  public UserNotificationJpaEntity toUserNotificationEntity(Notification domain, NotificationJpaEntity notificationEntity) {
    UserNotificationJpaEntity entity = new UserNotificationJpaEntity();
    entity.setUserId(domain.getUserId());
    entity.setNotification(notificationEntity);
    entity.setReadAt(domain.getReadAt());
    entity.setPushStatus(mapPushStatus(domain.getPushStatus()));
    entity.setPushTicketId(domain.getPushTicketId());
    return entity;
  }

  public NotificationJpaEntity toNotificationEntity(Notification domain) {
    NotificationJpaEntity entity = new NotificationJpaEntity();
    entity.setId(domain.getId());
    entity.setTitle(domain.getTitle());
    entity.setMessage(domain.getBody());
    entity.setType(mapType(domain.getType()));
    entity.setAdvertisementId(domain.getAdvertisementId());
    entity.setAdvertisementIds(new LinkedHashSet<>(domain.getAdvertisementIds()));
    entity.setDeepLink(domain.getDeepLink());
    entity.setCreatedAt(domain.getCreatedAt());
    return entity;
  }

  public NotificationPreference toDomain(NotificationPreferenceJpaEntity entity) {
    if (entity == null) return null;
    return NotificationPreference.restore(
      entity.getUserId(),
      entity.isPushEnabled(),
      entity.isNewPropertiesEnabled(),
      entity.isSuggestionsEnabled(),
      entity.getUpdatedAt()
    );
  }

  public NotificationPreferenceJpaEntity toEntity(NotificationPreference domain) {
    if (domain == null) return null;
    NotificationPreferenceJpaEntity entity = new NotificationPreferenceJpaEntity();
    entity.setUserId(domain.getUserId());
    entity.setPushEnabled(domain.isPushEnabled());
    entity.setNewPropertiesEnabled(domain.isNewPropertiesEnabled());
    entity.setSuggestionsEnabled(domain.isSuggestionsEnabled());
    return entity;
  }

  public void updateEntity(NotificationPreferenceJpaEntity entity, NotificationPreference domain) {
    entity.setPushEnabled(domain.isPushEnabled());
    entity.setNewPropertiesEnabled(domain.isNewPropertiesEnabled());
    entity.setSuggestionsEnabled(domain.isSuggestionsEnabled());
  }

  private NotificationType mapType(NotificationJpaEntity.Type type) {
    return switch (type) {
      case WELCOME -> NotificationType.WELCOME;
      case NEW_PROPERTY -> NotificationType.NEW_PROPERTY;
      case SUGGESTION -> NotificationType.SUGGESTION;
    };
  }

  private NotificationJpaEntity.Type mapType(NotificationType type) {
    return switch (type) {
      case WELCOME -> NotificationJpaEntity.Type.WELCOME;
      case NEW_PROPERTY -> NotificationJpaEntity.Type.NEW_PROPERTY;
      case SUGGESTION -> NotificationJpaEntity.Type.SUGGESTION;
    };
  }

  private PushStatus mapPushStatus(UserNotificationJpaEntity.PushStatus status) {
    return switch (status) {
      case PENDING -> PushStatus.PENDING;
      case SENT -> PushStatus.SENT;
      case FAILED -> PushStatus.FAILED;
      case SKIPPED -> PushStatus.SKIPPED;
    };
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