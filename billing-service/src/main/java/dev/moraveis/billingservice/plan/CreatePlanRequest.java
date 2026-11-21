package dev.moraveis.billingservice.plan;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreatePlanRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull
        @PositiveOrZero(message = "Amount must be greater than zero")
        @Digits(integer = 19, fraction = 4, message = "Price must have up to 19 integer digits and 4 decimal places")
        BigDecimal priceAmount,
        @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currency,
        @NotNull BillingPeriod billingPeriod
) {
}
