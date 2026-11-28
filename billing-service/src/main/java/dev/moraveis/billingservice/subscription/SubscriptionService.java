package dev.moraveis.billingservice.subscription;

import dev.moraveis.billingservice.customer.CustomerResponse;
import dev.moraveis.billingservice.customer.CustomerService;
import dev.moraveis.billingservice.helper.ConstraintViolationValidator;
import dev.moraveis.billingservice.plan.PlanResponse;
import dev.moraveis.billingservice.plan.PlanService;
import jakarta.transaction.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class SubscriptionService {

    private final CustomerService customerService;
    private final PlanService planService;
    private final SubscriptionRepository subscriptionRepository;
    private final Clock clock;

    public SubscriptionService(SubscriptionRepository subscriptionRepository, PlanService planService,
                               CustomerService customerService, Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.planService = planService;
        this.customerService = customerService;
        this.clock = clock;
    }

    public SubscriptionResponse findById(UUID id) {
        return SubscriptionResponse.from(findByIdOrThrow(id));
    }

    public Page<SubscriptionResponse> findAllSubscriptionsByCustomerId(UUID customerId, Pageable pageable) {
        return subscriptionRepository.findByCustomerId(customerId, pageable).map(SubscriptionResponse::from);
    }

    @Transactional(rollbackOn = Exception.class)
    public SubscriptionResponse createSubscription(CreateSubscriptionRequest request) {
        CustomerResponse customer = customerService.findById(request.customerId());
        PlanResponse plan = planService.findById(request.planId());

        if (!customer.currency().equalsIgnoreCase(plan.currency())) {
            throw new CurrencyConversionException("Currency conversion not supported");
        }

        LocalDate start = LocalDate.now(clock);
        Subscription subscription = new Subscription(customer.id(), plan.id(), plan.billingPeriod(), start);

        try {
            subscriptionRepository.saveAndFlush(subscription);
        } catch (DataIntegrityViolationException ex) {
            throw ConstraintViolationValidator.translate(ex, "uq_subscription_customer_active", ActiveSubscriptionExistsException::new);
        }
        return SubscriptionResponse.from(subscription);
    }

    @Transactional(rollbackOn = Exception.class)
    public SubscriptionResponse cancelSubscription(UUID id) {
        Subscription subscription = findByIdOrThrow(id);
        subscription.cancel();
        subscriptionRepository.saveAndFlush(subscription);
        return SubscriptionResponse.from(subscription);
    }

    private Subscription findByIdOrThrow(UUID id) {
        return subscriptionRepository.findById(id).orElseThrow(() -> new SubscriptionNotFoundException("Subscription with id " + id + " not found"));
    }
}
