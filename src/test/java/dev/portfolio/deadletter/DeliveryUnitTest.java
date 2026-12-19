package dev.portfolio.deadletter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DeliveryUnitTest {
    @Test
    void startsPendingAndPreservesPayload() {
        Delivery delivery = new Delivery("https://example.test/hook", "order-42", "{\"id\":42}");

        assertThat(delivery.id).isNotNull();
        assertThat(delivery.status).isEqualTo(Delivery.Status.PENDING);
        assertThat(delivery.attempts).isZero();
        assertThat(delivery.payload).isEqualTo("{\"id\":42}");
        assertThat(delivery.nextAttemptAt).isEqualTo(delivery.createdAt);
    }

    @Test
    void attemptRecordsResultAndSequence() {
        DeliveryAttempt attempt = new DeliveryAttempt(java.util.UUID.randomUUID(), 2, false, null, "Connection refused");

        assertThat(attempt.attemptNumber).isEqualTo(2);
        assertThat(attempt.succeeded).isFalse();
        assertThat(attempt.failure).isEqualTo("Connection refused");
        assertThat(attempt.attemptedAt).isNotNull();
    }
}
