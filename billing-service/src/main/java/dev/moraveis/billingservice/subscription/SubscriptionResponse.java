package dev.moraveis.billingservice.subscription;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionResponse(
        UUID id,
        SubscriptionStatus status,
        LocalDate startDate,
        LocalDate currentPeriodEnd,
        UUID customerId,
        UUID planId,
        Instant createdAt
) {
    public static SubscriptionResponse from(Subscription subscription) {
        return new SubscriptionResponse(subscription.getId(), subscription.getStatus(), subscription.getStartDate(),
                subscription.getCurrentPeriodEnd(), subscription.getCustomerId(), subscription.getPlanId(),
                subscription.getCreatedAt());
    }
}
