package com.penelopec.penelopemobileapi.notification.domain;

import java.util.List;

public interface PushSender {

  PushResult send(PushMessage message);

  List<PushResult> sendBatch(List<PushMessage> messages);

  void checkReceipts(List<String> ticketIds);

  record PushMessage(
    String token,
    String title,
    String body,
    PushData data
  ) {}

  record PushData(
    Long notificationId,
    NotificationType type,
    Long advertisementId,
    List<Long> advertisementIds,
    int advertisementCount,
    String url
  ) {}

  record PushResult(
    String ticketId,
    String token,
    Status status,
    String errorCode,
    String errorMessage
  ) {
    public enum Status {
      OK, ERROR
    }
  }
}