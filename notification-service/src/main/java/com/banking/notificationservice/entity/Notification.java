package com.banking.notificationservice.entity;



import com.banking.notificationservice.constants.NotificationType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "notifications", uniqueConstraints = {@UniqueConstraint(
                        name = "uk_notification_event_recipient", columnNames = {"event_id", "recipient_id"})}
)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private UUID recipientId;

    @Column(nullable = false)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType notificationType;

    @Column(nullable = false)
    private String title;

    private String accountType;

    private String transactionId;

    private Long accountId;

    private String recipientName;

    private String recipientEmail;

    private Instant occurredAt;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false)
    private boolean read = false;

    @Column(precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(length = 3)
    private String currency;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant readAt;

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }
}
