package dev.portfolio.deadletter;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_attempts", indexes = @Index(name = "idx_attempt_delivery", columnList = "delivery_id,attempt_number"),
        uniqueConstraints = @UniqueConstraint(name = "uq_attempt_number", columnNames = {"delivery_id", "attempt_number"}))
class DeliveryAttempt {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "delivery_id", nullable = false) UUID deliveryId;
    @Column(name = "attempt_number", nullable = false) int attemptNumber;
    @Column(nullable = false) Instant attemptedAt;
    @Column(nullable = false) boolean succeeded;
    Integer responseCode;
    @Column(length = 1000) String failure;

    protected DeliveryAttempt() {}

    DeliveryAttempt(UUID deliveryId, int attemptNumber, boolean succeeded, Integer responseCode, String failure) {
        this.deliveryId = deliveryId;
        this.attemptNumber = attemptNumber;
        this.attemptedAt = Instant.now();
        this.succeeded = succeeded;
        this.responseCode = responseCode;
        this.failure = failure;
    }
}
