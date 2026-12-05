package dev.moraveis.billingservice.subscription;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateSubscriptionRequest(
        @NotNull UUID customerId,
        @NotNull UUID planId
) {
}
