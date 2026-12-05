package com.penelopec.penelopemobileapi.notification.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SpringNotificationRepository extends JpaRepository<UserNotificationJpaEntity, Long> {

  @Query("""
    select userNotification from UserNotificationJpaEntity userNotification
    join fetch userNotification.notification
    where userNotification.userId = :userId
      and userNotification.deletedAt is null
    order by userNotification.createdAt desc
    """)
  List<UserNotificationJpaEntity> findInboxByUserId(@Param("userId") Long userId, Pageable pageable);

  @Query("""
    select count(userNotification) from UserNotificationJpaEntity userNotification
    where userNotification.userId = :userId
      and userNotification.deletedAt is null
    """)
  long countByUserId(@Param("userId") Long userId);

  @Query("""
    select count(userNotification) from UserNotificationJpaEntity userNotification
    where userNotification.userId = :userId
      and userNotification.deletedAt is null
      and userNotification.readAt is null
    """)
  long countUnreadByUserId(@Param("userId") Long userId);

  @Query("""
    select userNotification from UserNotificationJpaEntity userNotification
    join fetch userNotification.notification
    where userNotification.userId = :userId
      and userNotification.deletedAt is null
      and userNotification.pushStatus = com.penelopec.penelopemobileapi.notification.infrastructure.UserNotificationJpaEntity.PushStatus.PENDING
    """)
  List<UserNotificationJpaEntity> findPendingPushByUserId(@Param("userId") Long userId);

  @Query("""
    select userNotification from UserNotificationJpaEntity userNotification
    join fetch userNotification.notification
    where userNotification.userId = :userId
      and userNotification.deletedAt is null
      and userNotification.notification.type = :type
      and userNotification.createdAt > :since
    """)
  List<UserNotificationJpaEntity> findByUserIdAndTypeAndCreatedAtAfter(
    @Param("userId") Long userId,
    @Param("type") NotificationJpaEntity.Type type,
    @Param("since") Instant since);

  @Query("""
    select count(userNotification) from UserNotificationJpaEntity userNotification
    where userNotification.userId = :userId
      and userNotification.deletedAt is null
      and userNotification.notification.type = :type
      and userNotification.createdAt > :since
    """)
  long countByUserIdAndTypeAndCreatedAtAfter(
    @Param("userId") Long userId,
    @Param("type") NotificationJpaEntity.Type type,
    @Param("since") Instant since);

  @Query("""
    select userNotification from UserNotificationJpaEntity userNotification
    join fetch userNotification.notification
    where userNotification.notification.type = :type
      and userNotification.createdAt > :since
    """)
  List<UserNotificationJpaEntity> findByTypeAndCreatedAtAfter(
    @Param("type") NotificationJpaEntity.Type type,
    @Param("since") Instant since);

  @Query("""
    select distinct userNotification from UserNotificationJpaEntity userNotification
    join fetch userNotification.notification notification
    left join notification.advertisementIds notifiedAdvertisementId
    where notification.type = :type
      and (
        notifiedAdvertisementId in :advertisementIds
        or notification.advertisementId in :advertisementIds
      )
    """)
  List<UserNotificationJpaEntity> findByTypeAndAdvertisementIds(
    @Param("type") NotificationJpaEntity.Type type,
    @Param("advertisementIds") List<Long> advertisementIds);

  @Query("""
    select userNotification from UserNotificationJpaEntity userNotification
    join fetch userNotification.notification
    where userNotification.pushStatus = com.penelopec.penelopemobileapi.notification.infrastructure.UserNotificationJpaEntity.PushStatus.SENT
      and userNotification.createdAt > :since
    """)
  List<UserNotificationJpaEntity> findPendingPushForReceipts(@Param("since") Instant since);

  Optional<UserNotificationJpaEntity> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

  @Query("""
    select userNotification from UserNotificationJpaEntity userNotification
    join userNotification.notification notification
    where notification.id = :notificationId
      and userNotification.userId = :userId
    """)
  Optional<UserNotificationJpaEntity> findForUpdateByNotificationIdAndUserId(
    @Param("notificationId") Long notificationId,
    @Param("userId") Long userId);
}