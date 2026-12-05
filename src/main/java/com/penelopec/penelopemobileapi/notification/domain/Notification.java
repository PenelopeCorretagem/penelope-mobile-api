package com.penelopec.penelopemobileapi.notification.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class Notification {

  private final Long id;
  private final Long userId;
  private final NotificationType type;
  private final String title;
  private final String body;
  private final Long advertisementId;
  private final List<Long> advertisementIds;
  private final String deepLink;
  private final PushStatus pushStatus;
  private final Instant createdAt;
  private Instant readAt;
  private String pushTicketId;

  private Notification(Long id, Long userId, NotificationType type, String title, String body,
                       Long advertisementId, List<Long> advertisementIds, String deepLink,
                       PushStatus pushStatus, Instant createdAt, Instant readAt, String pushTicketId) {
    this.id = id;
    this.userId = userId;
    this.type = type;
    this.title = title;
    this.body = body;
    this.advertisementIds = normalizeAdvertisementIds(advertisementId, advertisementIds);
    this.advertisementId = advertisementId != null
      ? advertisementId
      : this.advertisementIds.stream().findFirst().orElse(null);
    this.deepLink = deepLink;
    this.pushStatus = pushStatus;
    this.createdAt = createdAt;
    this.readAt = readAt;
    this.pushTicketId = pushTicketId;
  }

  public static Notification createWelcome(Long userId, String title, String body,
                                           PushStatus pushStatus, Instant now) {
    return new Notification(null, userId, NotificationType.WELCOME, title, body,
                            null, List.of(), null, pushStatus, now, null, null);
  }

  public static Notification createNewProperty(Long userId, String title, String body,
                                               Long advertisementId, String deepLink,
                                               PushStatus pushStatus, Instant now) {
    return createNewProperties(userId, List.of(advertisementId), title, body, deepLink, pushStatus, now);
  }

  public static Notification createNewProperties(Long userId, List<Long> advertisementIds,
                                                 String title, String body, String deepLink,
                                                 PushStatus pushStatus, Instant now) {
    Long firstAdvertisementId = advertisementIds.stream().findFirst()
      .orElseThrow(() -> new IllegalArgumentException("At least one advertisement is required"));
    return new Notification(null, userId, NotificationType.NEW_PROPERTY, title, body,
                            firstAdvertisementId, advertisementIds, deepLink, pushStatus, now, null, null);
  }

  public static Notification createSuggestion(Long userId, String title, String body,
                                              Long advertisementId, String deepLink,
                                              PushStatus pushStatus, Instant now) {
    return new Notification(null, userId, NotificationType.SUGGESTION, title, body,
                            advertisementId, idsFor(advertisementId), deepLink, pushStatus, now, null, null);
  }

  public static Notification restore(Long id, Long userId, NotificationType type,
                                     String title, String body, Long advertisementId,
                                     String deepLink, PushStatus pushStatus,
                                     Instant createdAt, Instant readAt) {
    return restore(id, userId, type, title, body, advertisementId, deepLink,
                   pushStatus, createdAt, readAt, null);
  }

  public static Notification restore(Long id, Long userId, NotificationType type,
                                     String title, String body, Long advertisementId,
                                     String deepLink, PushStatus pushStatus,
                                     Instant createdAt, Instant readAt, String pushTicketId) {
    return new Notification(id, userId, type, title, body, advertisementId,
                            idsFor(advertisementId), deepLink, pushStatus, createdAt, readAt, pushTicketId);
  }

  public static Notification restoreWithAdvertisementIds(Long id, Long userId, NotificationType type,
                                                         String title, String body, Long advertisementId,
                                                         List<Long> advertisementIds, String deepLink,
                                                         PushStatus pushStatus, Instant createdAt,
                                                         Instant readAt, String pushTicketId) {
    return new Notification(id, userId, type, title, body, advertisementId, advertisementIds,
                            deepLink, pushStatus, createdAt, readAt, pushTicketId);
  }

  private static List<Long> idsFor(Long advertisementId) {
    return advertisementId == null ? List.of() : List.of(advertisementId);
  }

  private static List<Long> normalizeAdvertisementIds(Long advertisementId, List<Long> advertisementIds) {
    LinkedHashSet<Long> uniqueIds = new LinkedHashSet<>();
    if (advertisementIds != null) {
      advertisementIds.stream().filter(id -> id != null).forEach(uniqueIds::add);
    }
    if (advertisementId != null) {
      uniqueIds.add(advertisementId);
    }
    return List.copyOf(new ArrayList<>(uniqueIds));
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
  public List<Long> getAdvertisementIds() { return advertisementIds; }
  public String getDeepLink() { return deepLink; }
  public PushStatus getPushStatus() { return pushStatus; }
  public Instant getCreatedAt() { return createdAt; }
  public Instant getReadAt() { return readAt; }
  public String getPushTicketId() { return pushTicketId; }
}
