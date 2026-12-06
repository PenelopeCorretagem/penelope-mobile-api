package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JpaNotificationRepositoryTest {

  private final SpringNotificationRepository springRepository = mock(SpringNotificationRepository.class);
  private final SpringNotificationEntityRepository notificationEntityRepository = mock(SpringNotificationEntityRepository.class);
  private final NotificationMapper mapper = mock(NotificationMapper.class);
  private final JpaNotificationRepository repository = new JpaNotificationRepository(
    springRepository,
    notificationEntityRepository,
    mapper
  );

  @Test
  void shouldPersistPushTicketWhenUpdatingAnExistingNotification() {
    UserNotificationJpaEntity existing = new UserNotificationJpaEntity();
    Instant readAt = Instant.parse("2026-12-04T22:01:00Z");
    existing.setReadAt(readAt);
    Notification updated = Notification.restore(
      42L,
      7L,
      NotificationType.NEW_PROPERTY,
      "Novo imóvel",
      "Novo imóvel em São Paulo",
      9L,
      null,
      PushStatus.SENT,
      Instant.parse("2026-12-04T22:00:00Z"),
      null,
      "expo-ticket"
    );
    when(springRepository.findForUpdateByNotificationIdAndUserId(42L, 7L)).thenReturn(Optional.of(existing));
    when(springRepository.save(existing)).thenReturn(existing);
    when(mapper.toDomain(existing)).thenReturn(updated);

    repository.save(updated);

    assertThat(existing.getPushTicketId()).isEqualTo("expo-ticket");
    assertThat(existing.getPushStatus()).isEqualTo(UserNotificationJpaEntity.PushStatus.SENT);
    assertThat(existing.getReadAt()).isEqualTo(readAt);
  }

  @Test
  void shouldMapGroupedAdvertisementIdsAndLegacyPrimaryId() {
    NotificationJpaEntity notificationEntity = new NotificationJpaEntity();
    notificationEntity.setId(42L);
    notificationEntity.setType(NotificationJpaEntity.Type.NEW_PROPERTY);
    notificationEntity.setTitle("4 novos imóveis para você!");
    notificationEntity.setMessage("Confira as novidades.");
    notificationEntity.setAdvertisementId(20L);
    notificationEntity.setAdvertisementIds(Set.of(20L, 21L, 22L, 23L));

    UserNotificationJpaEntity userNotification = new UserNotificationJpaEntity();
    userNotification.setUserId(7L);
    userNotification.setNotification(notificationEntity);
    userNotification.setPushStatus(UserNotificationJpaEntity.PushStatus.SKIPPED);

    Notification mapped = new NotificationMapper().toDomain(userNotification);

    assertThat(mapped.getAdvertisementId()).isEqualTo(20L);
    assertThat(mapped.getAdvertisementIds()).containsExactly(20L, 21L, 22L, 23L);
  }
}
