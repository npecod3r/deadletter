package dev.portfolio.deadletter;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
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

    DeliveryService(DeliveryRepository deliveries, DeliveryAttemptRepository attempts) {
        this.deliveries = deliveries;
        this.attempts = attempts;
    }

    @Transactional
    Delivery enqueue(String destination, String key, String payload) {
        return deliveries.findByDestinationAndIdempotencyKey(destination, key)
                .orElseGet(() -> deliveries.save(new Delivery(destination, key, payload)));
    }

    List<Delivery> list() { return deliveries.findAll(); }
    List<DeliveryAttempt> history(UUID id) { return attempts.findAllByDeliveryIdOrderByAttemptNumberAsc(id); }

    @Transactional
    Delivery replay(UUID id) {
        Delivery delivery = deliveries.findById(id).orElseThrow(() -> new IllegalArgumentException("Delivery not found"));
        delivery.status = Delivery.Status.PENDING;
        delivery.attempts = 0;
        delivery.nextAttemptAt = Instant.now();
        return delivery;
    }

    @Transactional
    void dispatchDue() {
        for (Delivery delivery : deliveries.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(Delivery.Status.PENDING, Instant.now())) {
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
                attempts.save(new DeliveryAttempt(delivery.id, number, false, null, failure.getMessage()));
                delivery.attempts = number;
                if (number >= MAX_ATTEMPTS) delivery.status = Delivery.Status.DEAD;
                else delivery.nextAttemptAt = Instant.now().plus(Duration.ofSeconds(1L << (number - 1)));
            }
        }
    }
}
