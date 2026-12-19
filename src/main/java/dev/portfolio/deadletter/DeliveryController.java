package dev.portfolio.deadletter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Validated
class DeliveryController {
    record EnqueueRequest(@NotBlank String destination, @NotBlank @Size(max = 128) String idempotencyKey,
                         @NotBlank @Size(max = 65536) String payload) {}

    private final DeliveryService service;
    DeliveryController(DeliveryService service) { this.service = service; }

    @PostMapping("/deliveries")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Delivery enqueue(@Valid @RequestBody EnqueueRequest request) {
        return service.enqueue(request.destination(), request.idempotencyKey(), request.payload());
    }

    @GetMapping("/deliveries") List<Delivery> list() { return service.list(); }
    @GetMapping("/deliveries/{id}/attempts") List<DeliveryAttempt> history(@PathVariable UUID id) { return service.history(id); }
    @PostMapping("/deliveries/{id}/replay") Delivery replay(@PathVariable UUID id) { return service.replay(id); }

    @Scheduled(fixedDelayString = "${deadletter.worker.interval-ms:1000}")
    void poll() { service.dispatchDue(); }
}
