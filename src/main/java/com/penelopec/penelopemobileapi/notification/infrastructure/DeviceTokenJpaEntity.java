package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.shared.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "device_token")
@Getter
@Setter
@NoArgsConstructor
public class DeviceTokenJpaEntity extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Column(name = "expo_push_token", nullable = false, unique = true, length = 512)
  private String expoPushToken;

  @Column(name = "platform", nullable = false, length = 16)
  @Convert(converter = DeviceTokenPlatformConverter.class)
  private Platform platform;

  @Column(name = "active", nullable = false)
  private boolean active = true;

  @Column(name = "last_seen_at", nullable = false)
  private Instant lastSeenAt;

  public enum Platform {
    IOS, ANDROID;

    public static Platform fromString(String value) {
      if (value == null) return null;
      return valueOf(value.toUpperCase());
    }
  }
}