package com.penelopec.penelopemobileapi.notification.application;

import java.time.Instant;
import java.util.List;

public record UserNotificationResponse(
  Long userNotificationId,
  Long id,
  String type,
  String title,
  String message,
  Instant createdAt,
  Instant readAt,
  Long advertisementId,
  List<Long> advertisementIds,
  int advertisementCount
) {
}