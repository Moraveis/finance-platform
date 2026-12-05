package dev.moraveis.billingservice.subscription;

import dev.moraveis.billingservice.plan.BillingPeriod;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SourceType;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Getter
@Table(name = "subscription")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Subscription {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Setter
    @Column(length = 10, name = "status")
    @Enumerated(EnumType.STRING)
    private SubscriptionStatus status;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "current_period_end")
    private LocalDate currentPeriodEnd;

    @CreationTimestamp(source = SourceType.DB)
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp(source = SourceType.DB)
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "plan_id")
    private UUID planId;

    @Column(name = "current_subscription_period")
    private Integer currentSubscriptionPeriod;

    @Version
    private Long version;

    public Subscription(UUID customerId, UUID planId, BillingPeriod billingPeriod, LocalDate startDate) {
        this.status = SubscriptionStatus.ACTIVE;
        this.customerId = customerId;
        this.currentSubscriptionPeriod = 1;
        this.planId = planId;
        this.startDate = startDate;
        this.currentPeriodEnd = billingPeriod.advance(startDate, this.currentSubscriptionPeriod);
    }

    public boolean renew(BillingPeriod billingPeriod) {
        if (this.status != SubscriptionStatus.ACTIVE) {
            throw new SubscriptionRenewException("Cannot renew a subscription that is canceled.");
        }

        this.currentSubscriptionPeriod += 1;
        this.currentPeriodEnd = billingPeriod.advance(startDate, this.currentSubscriptionPeriod);

        return true;
    }

    public void cancel() {
        this.status = SubscriptionStatus.CANCELED;
    }

}
