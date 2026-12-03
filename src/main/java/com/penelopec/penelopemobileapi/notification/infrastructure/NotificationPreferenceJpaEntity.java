package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.shared.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "notification_preference")
@Getter
@Setter
@NoArgsConstructor
public class NotificationPreferenceJpaEntity extends AuditableEntity {

  @Id
  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Column(name = "push_enabled", nullable = false)
  private boolean pushEnabled = true;

  @Column(name = "new_properties_enabled", nullable = false)
  private boolean newPropertiesEnabled = true;

  @Column(name = "suggestions_enabled", nullable = false)
  private boolean suggestionsEnabled = true;
}