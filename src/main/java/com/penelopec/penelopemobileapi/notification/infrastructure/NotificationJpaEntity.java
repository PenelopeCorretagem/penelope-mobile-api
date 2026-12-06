package com.penelopec.penelopemobileapi.notification.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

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

  @BatchSize(size = 50)
  @ElementCollection(fetch = FetchType.LAZY)
  @CollectionTable(
    name = "notificacao_anuncio",
    joinColumns = @JoinColumn(name = "notificacao_id"),
    uniqueConstraints = @UniqueConstraint(
      name = "uq_notificacao_anuncio",
      columnNames = {"notificacao_id", "anuncio_id"}
    )
  )
  @Column(name = "anuncio_id", nullable = false)
  private Set<Long> advertisementIds = new HashSet<>();

  @Column(name = "deep_link", length = 256)
  private String deepLink;

  @Column(name = "criado_em", nullable = false)
  private Instant createdAt;

  public enum Type {
    WELCOME, NEW_PROPERTY, SUGGESTION
  }
}