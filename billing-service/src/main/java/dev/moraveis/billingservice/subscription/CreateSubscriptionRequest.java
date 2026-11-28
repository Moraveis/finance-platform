package dev.moraveis.billingservice.subscription;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record CreateSubscriptionRequest(
        @NotBlank UUID customerId,
        @NotBlank UUID planId
) {
}
