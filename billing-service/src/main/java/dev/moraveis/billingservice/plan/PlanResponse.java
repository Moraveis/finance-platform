package dev.moraveis.billingservice.plan;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PlanResponse(
        UUID id,
        String name,
        BigDecimal priceAmount,
        String currency,
        BillingPeriod billingPeriod,
        Instant createdAt
) {
    public static PlanResponse from(Plan plan) {
        return new PlanResponse(plan.getId(), plan.getName(),
                plan.getPriceAmount(), plan.getCurrency(), plan.getBillingPeriod(), plan.getCreatedAt());
    }
}
