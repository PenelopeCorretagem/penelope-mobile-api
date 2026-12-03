package com.penelopec.penelopemobileapi.notification.infrastructure;

import jakarta.persistence.Column;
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
@Table(name = "notificacao")
@Getter
@Setter
@NoArgsConstructor
public class NotificationJpaEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "tipo", nullable = false, length = 32)
  @Enumerated(EnumType.STRING)
  private Type type;

  @Column(name = "titulo", nullable = false)
  private String title;

  @Column(name = "mensagem", nullable = false)
  private String message;

  @Column(name = "advertisement_id")
  private Long advertisementId;

  @Column(name = "deep_link", length = 256)
  private String deepLink;

  @Column(name = "criado_em", nullable = false)
  private Instant createdAt;

  public enum Type {
    WELCOME, NEW_PROPERTY, SUGGESTION
  }
}