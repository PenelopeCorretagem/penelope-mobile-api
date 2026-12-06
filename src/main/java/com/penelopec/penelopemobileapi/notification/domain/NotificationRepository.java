package com.penelopec.penelopemobileapi.notification.domain;

import com.penelopec.penelopemobileapi.shared.core.collections.Page;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository {
  Optional<Notification> findById(Long id);
  List<Notification> findByUserId(Long userId, int page, int size);
  long countByUserId(Long userId);
  long countUnreadByUserId(Long userId);
  List<Notification> findPendingPushByUserId(Long userId);
  List<Notification> findByUserIdAndTypeAndCreatedAtAfter(Long userId, NotificationType type, Instant since);
  long countByUserIdAndTypeAndCreatedAtAfter(Long userId, NotificationType type, Instant since);
  List<Notification> findByTypeAndCreatedAtAfter(NotificationType type, Instant since);
  List<Notification> findByTypeAndAdvertisementIds(NotificationType type, List<Long> advertisementIds);
  List<Notification> findPendingPushForReceipts(Instant since);
  Notification save(Notification notification);
}