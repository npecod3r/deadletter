package dev.portfolio.deadletter;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

@Service
class DeliveryService {
    private static final int MAX_ATTEMPTS = 5;
    private final DeliveryRepository deliveries;
    private final DeliveryAttemptRepository attempts;
    private final RestClient http = RestClient.builder().build();
    private final String workerId = UUID.randomUUID().toString();

    DeliveryService(DeliveryRepository deliveries, DeliveryAttemptRepository attempts) {
        this.deliveries = deliveries;
        this.attempts = attempts;
    }

    @Transactional
    Delivery enqueue(String destination, String key, String payload) {
        return deliveries.findByDestinationAndIdempotencyKey(destination, key).orElseGet(() -> {
            try {
                return deliveries.saveAndFlush(new Delivery(destination, key, payload));
            } catch (org.springframework.dao.DataIntegrityViolationException duplicate) {
                return deliveries.findByDestinationAndIdempotencyKey(destination, key).orElseThrow(() -> duplicate);
            }
        });
    }

    List<Delivery> list() { return deliveries.findAllByOrderByCreatedAtDesc(); }
    List<DeliveryAttempt> history(UUID id) { return attempts.findAllByDeliveryIdOrderByAttemptNumberAsc(id); }

    @Transactional
    Delivery replay(UUID id) {
        Delivery delivery = deliveries.findById(id).orElseThrow(() -> new IllegalArgumentException("Delivery not found"));
        delivery.status = Delivery.Status.PENDING;
        delivery.attempts = 0;
        delivery.nextAttemptAt = Instant.now();
        delivery.lockOwner = null;
        delivery.lockedUntil = null;
        return delivery;
    }

    @Transactional
    void dispatchDue() {
        Instant now = Instant.now();
        deliveries.claimDue(workerId, now.plusSeconds(45), now);
        for (Delivery delivery : deliveries.findAllByLockOwnerAndStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                workerId, Delivery.Status.PENDING, now.plusSeconds(45))) {
            int number = delivery.attempts + 1;
            try {
                int code = http.post().uri(delivery.destination).header("Content-Type", "application/json")
                        .header("Idempotency-Key", delivery.idempotencyKey).body(delivery.payload)
                        .retrieve().onStatus(HttpStatusCode::isError, (request, response) -> {
                            throw new IllegalStateException("Destination returned HTTP " + response.getStatusCode().value());
                        }).toBodilessEntity().getStatusCode().value();
                attempts.save(new DeliveryAttempt(delivery.id, number, true, code, null));
                delivery.status = Delivery.Status.DELIVERED;
                delivery.deliveredAt = Instant.now();
                delivery.attempts = number;
            } catch (Exception failure) {
                String message = failure.getMessage();
                attempts.save(new DeliveryAttempt(delivery.id, number, false, null,
                        message == null ? failure.getClass().getSimpleName() : message.substring(0, Math.min(1000, message.length()))));
                delivery.attempts = number;
                if (number >= MAX_ATTEMPTS) delivery.status = Delivery.Status.DEAD;
                else {
                    long baseDelay = 1L << (number - 1);
                    long jitter = ThreadLocalRandom.current().nextLong(Math.max(1, baseDelay / 4));
                    delivery.nextAttemptAt = Instant.now().plus(Duration.ofMillis((baseDelay + jitter) * 1000));
                }
            }
            delivery.lockOwner = null;
            delivery.lockedUntil = null;
        }
    }
}

