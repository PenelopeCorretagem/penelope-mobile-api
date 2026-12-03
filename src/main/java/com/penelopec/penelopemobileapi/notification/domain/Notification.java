package com.penelopec.penelopemobileapi.notification.domain;

import java.time.Instant;

public class Notification {

  private final Long id;
  private final Long userId;
  private final NotificationType type;
  private final String title;
  private final String body;
  private final Long advertisementId;
  private final String deepLink;
  private final PushStatus pushStatus;
  private final Instant createdAt;
  private Instant readAt;
  private String pushTicketId;

  public Notification(Long id, Long userId, NotificationType type, String title, String body,
                      Long advertisementId, String deepLink, PushStatus pushStatus,
                      Instant createdAt, Instant readAt) {
    this(id, userId, type, title, body, advertisementId, deepLink, pushStatus, createdAt, readAt, null);
  }

  public Notification(Long id, Long userId, NotificationType type, String title, String body,
                      Long advertisementId, String deepLink, PushStatus pushStatus,
                      Instant createdAt, Instant readAt, String pushTicketId) {
    this.id = id;
    this.userId = userId;
    this.type = type;
    this.title = title;
    this.body = body;
    this.advertisementId = advertisementId;
    this.deepLink = deepLink;
    this.pushStatus = pushStatus;
    this.createdAt = createdAt;
    this.readAt = readAt;
    this.pushTicketId = pushTicketId;
  }

  public static Notification createWelcome(Long userId, String title, String body,
                                           PushStatus pushStatus, Instant now) {
    return new Notification(null, userId, NotificationType.WELCOME, title, body,
                            null, null, pushStatus, now, null, null);
  }

  public static Notification createNewProperty(Long userId, String title, String body,
                                               Long advertisementId, String deepLink,
                                               PushStatus pushStatus, Instant now) {
    return new Notification(null, userId, NotificationType.NEW_PROPERTY, title, body,
                            advertisementId, deepLink, pushStatus, now, null, null);
  }

  public static Notification createSuggestion(Long userId, String title, String body,
                                              Long advertisementId, String deepLink,
                                              PushStatus pushStatus, Instant now) {
    return new Notification(null, userId, NotificationType.SUGGESTION, title, body,
                            advertisementId, deepLink, pushStatus, now, null, null);
  }

  public static Notification restore(Long id, Long userId, NotificationType type,
                                     String title, String body, Long advertisementId,
                                     String deepLink, PushStatus pushStatus,
                                     Instant createdAt, Instant readAt) {
    return new Notification(id, userId, type, title, body, advertisementId, deepLink,
                            pushStatus, createdAt, readAt, null);
  }

  public static Notification restore(Long id, Long userId, NotificationType type,
                                     String title, String body, Long advertisementId,
                                     String deepLink, PushStatus pushStatus,
                                     Instant createdAt, Instant readAt, String pushTicketId) {
    return new Notification(id, userId, type, title, body, advertisementId, deepLink,
                            pushStatus, createdAt, readAt, pushTicketId);
  }

  public void markAsRead(Instant now) {
    this.readAt = now;
  }

  public boolean isRead() {
    return readAt != null;
  }

  public void setPushTicketId(String pushTicketId) {
    this.pushTicketId = pushTicketId;
  }

  public Long getId() { return id; }
  public Long getUserId() { return userId; }
  public NotificationType getType() { return type; }
  public String getTitle() { return title; }
  public String getBody() { return body; }
  public Long getAdvertisementId() { return advertisementId; }
  public String getDeepLink() { return deepLink; }
  public PushStatus getPushStatus() { return pushStatus; }
  public Instant getCreatedAt() { return createdAt; }
  public Instant getReadAt() { return readAt; }
  public String getPushTicketId() { return pushTicketId; }
}