package com.penelopec.penelopemobileapi.notification.domain;

import java.time.Instant;

public class DeviceToken {

  private final Long id;
  private final Long userId;
  private final String expoPushToken;
  private final Platform platform;
  private boolean active;
  private final Instant createdAt;
  private Instant lastSeenAt;

  public DeviceToken(Long id, Long userId, String expoPushToken, Platform platform,
                     boolean active, Instant createdAt, Instant lastSeenAt) {
    this.id = id;
    this.userId = userId;
    this.expoPushToken = expoPushToken;
    this.platform = platform;
    this.active = active;
    this.createdAt = createdAt;
    this.lastSeenAt = lastSeenAt;
  }

  public static DeviceToken create(Long userId, String expoPushToken, Platform platform, Instant now) {
    return new DeviceToken(null, userId, expoPushToken, platform, true, now, now);
  }

  public static DeviceToken restore(Long id, Long userId, String expoPushToken, Platform platform,
                                    boolean active, Instant createdAt, Instant lastSeenAt) {
    return new DeviceToken(id, userId, expoPushToken, platform, active, createdAt, lastSeenAt);
  }

  public void markActive(Instant now) {
    this.active = true;
    this.lastSeenAt = now;
  }

  public void markInactive() {
    this.active = false;
  }

  public void updateLastSeen(Instant now) {
    this.lastSeenAt = now;
  }

  public Long getId() { return id; }
  public Long getUserId() { return userId; }
  public String getExpoPushToken() { return expoPushToken; }
  public Platform getPlatform() { return platform; }
  public boolean isActive() { return active; }
  public Instant getCreatedAt() { return createdAt; }
  public Instant getLastSeenAt() { return lastSeenAt; }

  public enum Platform {
    IOS, ANDROID
  }
}