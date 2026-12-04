package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.shared.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(
    name = "usuario_notificacao",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_usuario_notificacao",
        columnNames = {"usuario_id", "notificacao_id"}
    )
)
@Getter
@Setter
@NoArgsConstructor
public class UserNotificationJpaEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "notificacao_id", nullable = false)
    private NotificationJpaEntity notification;

    @Column(name = "lida_em")
    private Instant readAt;

    @Column(name = "excluida_em")
    private Instant deletedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "push_status", nullable = false, length = 16)
    private PushStatus pushStatus = PushStatus.PENDING;

    @Column(name = "push_ticket_id", length = 128)
    private String pushTicketId;

    public enum PushStatus {
        PENDING, SENT, FAILED, SKIPPED
    }

    public String getPushTicketId() {
        return pushTicketId;
    }

    public void setPushTicketId(String pushTicketId) {
        this.pushTicketId = pushTicketId;
    }
}
