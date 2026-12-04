package com.penelopec.penelopemobileapi.notification.domain;

import java.time.Instant;

public class NotificationPreference {

  private final Long userId;
  private boolean pushEnabled;
  private boolean newPropertiesEnabled;
  private boolean suggestionsEnabled;
  private Instant updatedAt;

  public NotificationPreference(Long userId, boolean pushEnabled, boolean newPropertiesEnabled,
                                boolean suggestionsEnabled, Instant updatedAt) {
    this.userId = userId;
    this.pushEnabled = pushEnabled;
    this.newPropertiesEnabled = newPropertiesEnabled;
    this.suggestionsEnabled = suggestionsEnabled;
    this.updatedAt = updatedAt;
  }

  public static NotificationPreference createDefault(Long userId, Instant now) {
    return new NotificationPreference(userId, true, true, true, now);
  }

  public static NotificationPreference restore(Long userId, boolean pushEnabled,
                                               boolean newPropertiesEnabled,
                                               boolean suggestionsEnabled, Instant updatedAt) {
    return new NotificationPreference(userId, pushEnabled, newPropertiesEnabled,
                                      suggestionsEnabled, updatedAt);
  }

  public void update(boolean pushEnabled, boolean newPropertiesEnabled, boolean suggestionsEnabled,
                     Instant now) {
    this.pushEnabled = pushEnabled;
    this.newPropertiesEnabled = newPropertiesEnabled;
    this.suggestionsEnabled = suggestionsEnabled;
    this.updatedAt = now;
  }

  public Long getUserId() { return userId; }
  public boolean isPushEnabled() { return pushEnabled; }
  public boolean isNewPropertiesEnabled() { return newPropertiesEnabled; }
  public boolean isSuggestionsEnabled() { return suggestionsEnabled; }
  public Instant getUpdatedAt() { return updatedAt; }
}