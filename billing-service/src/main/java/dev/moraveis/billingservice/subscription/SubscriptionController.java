package dev.moraveis.billingservice.subscription;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

import java.util.UUID;

@RestController
@RequestMapping(path = "/api/v1/subscriptions", produces = MediaType.APPLICATION_JSON_VALUE)
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping(path = "/{id}")
    public SubscriptionResponse getSubscription(@PathVariable(name = "id") UUID id) {
        return subscriptionService.findById(id);
    }

    @GetMapping(path = "/customer/{id}")
    public Page<SubscriptionResponse> getSubscriptions(@PathVariable(name = "id") UUID customerId, Pageable pageable) {
        return subscriptionService.findAllSubscriptionsByCustomerId(customerId, pageable);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SubscriptionResponse> createSubscription(@Valid @RequestBody CreateSubscriptionRequest request) {
        SubscriptionResponse subscription = subscriptionService.createSubscription(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(subscription.id()).toUri();
        return ResponseEntity.created(location).body(subscription);
    }

    @PostMapping(path = "/{id}/cancel")
    public SubscriptionResponse cancelSubscription(@PathVariable(name = "id") UUID id) {
        return subscriptionService.cancelSubscription(id);
    }

}
