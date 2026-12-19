package dev.portfolio.deadletter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface DeliveryRepository extends JpaRepository<Delivery, UUID> {
    Optional<Delivery> findByDestinationAndIdempotencyKey(String destination, String idempotencyKey);
    List<Delivery> findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(Delivery.Status status, Instant now);
}

interface DeliveryAttemptRepository extends JpaRepository<DeliveryAttempt, Long> {
    List<DeliveryAttempt> findAllByDeliveryIdOrderByAttemptNumberAsc(UUID deliveryId);
}
