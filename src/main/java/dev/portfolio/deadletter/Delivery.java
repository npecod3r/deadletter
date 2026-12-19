package dev.portfolio.deadletter;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "deliveries", indexes = @Index(name = "idx_delivery_due", columnList = "status,next_attempt_at"))
class Delivery {
    enum Status { PENDING, DELIVERED, DEAD }

    @Id UUID id;
    @Column(nullable = false, length = 200) String destination;
    @Column(nullable = false, length = 128) String idempotencyKey;
    @Column(nullable = false, columnDefinition = "text") String payload;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) Status status;
    @Column(nullable = false) int attempts;
    @Column(nullable = false) Instant createdAt;
    @Column(nullable = false) Instant nextAttemptAt;
    Instant deliveredAt;

    protected Delivery() {}

    Delivery(String destination, String idempotencyKey, String payload) {
        this.id = UUID.randomUUID();
        this.destination = destination;
        this.idempotencyKey = idempotencyKey;
        this.payload = payload;
        this.status = Status.PENDING;
        this.createdAt = Instant.now();
        this.nextAttemptAt = createdAt;
    }
}
