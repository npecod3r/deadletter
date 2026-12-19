package dev.portfolio.deadletter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface DeliveryRepository extends JpaRepository<Delivery, UUID> {
    Optional<Delivery> findByDestinationAndIdempotencyKey(String destination, String idempotencyKey);
    List<Delivery> findAllByOrderByCreatedAtDesc();

    @Modifying
    @Query(value = """
            update deliveries
               set lock_owner = :owner, locked_until = :until
             where id in (
                 select id from deliveries
                  where status = 'PENDING' and next_attempt_at <= :now
                    and (locked_until is null or locked_until < :now)
                  order by created_at asc
                  for update skip locked
                  limit 20
             )
            """, nativeQuery = true)
    int claimDue(@Param("owner") String owner, @Param("until") Instant until, @Param("now") Instant now);

    List<Delivery> findAllByLockOwnerAndStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
            String lockOwner, Delivery.Status status, Instant now);
}

interface DeliveryAttemptRepository extends JpaRepository<DeliveryAttempt, Long> {
    List<DeliveryAttempt> findAllByDeliveryIdOrderByAttemptNumberAsc(UUID deliveryId);
}
