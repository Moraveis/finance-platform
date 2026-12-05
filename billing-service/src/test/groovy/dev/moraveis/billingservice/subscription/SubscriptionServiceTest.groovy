package dev.moraveis.billingservice.subscription

import dev.moraveis.billingservice.customer.CustomerNotFoundException
import dev.moraveis.billingservice.customer.CustomerResponse
import dev.moraveis.billingservice.customer.CustomerService
import dev.moraveis.billingservice.plan.BillingPeriod
import dev.moraveis.billingservice.plan.PlanNotFoundException
import dev.moraveis.billingservice.plan.PlanResponse
import dev.moraveis.billingservice.plan.PlanService
import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import spock.lang.Specification
import spock.lang.Subject

import java.sql.SQLException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class SubscriptionServiceTest extends Specification {

    static final Instant NOW = Instant.parse('2026-01-31T10:00:00Z')
    static final LocalDate TODAY = LocalDate.of(2026, 1, 31)

    SubscriptionRepository subscriptionRepository = Mock()
    PlanService planService = Mock()
    CustomerService customerService = Mock()
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC)

    @Subject
    SubscriptionService subscriptionService = new SubscriptionService(subscriptionRepository, planService, customerService, clock)

    UUID customerId = UUID.randomUUID()
    UUID planId = UUID.randomUUID()

    def 'findById - returns the subscription when it exists'() {
        given:
        def id = UUID.randomUUID()
        def subscription = subscription(id, BillingPeriod.MONTHLY, TODAY)

        when:
        def response = subscriptionService.findById(id)

        then:
        1 * subscriptionRepository.findById(id) >> Optional.of(subscription)

        and:
        response.id() == id
        response.status() == SubscriptionStatus.ACTIVE
        response.startDate() == TODAY
        response.currentPeriodEnd() == LocalDate.of(2026, 2, 28)
        response.customerId() == customerId
        response.planId() == planId
        response.createdAt() == subscription.createdAt
    }

    def 'findById - throws SubscriptionNotFoundException when the subscription does not exist'() {
        given:
        def id = UUID.randomUUID()

        when:
        subscriptionService.findById(id)

        then:
        1 * subscriptionRepository.findById(id) >> Optional.empty()

        and:
        def ex = thrown(SubscriptionNotFoundException)
        ex.message == "Subscription with id $id not found"
    }

    def 'findAllSubscriptionsByCustomerId - maps the repository page to a page of responses'() {
        given:
        def pageable = PageRequest.of(0, 2)
        def first = subscription(UUID.randomUUID(), BillingPeriod.MONTHLY, TODAY)
        def second = subscription(UUID.randomUUID(), BillingPeriod.YEARLY, TODAY.minusYears(1))
        second.cancel()

        when:
        def page = subscriptionService.findAllSubscriptionsByCustomerId(customerId, pageable)

        then:
        1 * subscriptionRepository.findByCustomerId(customerId, pageable) >> new PageImpl<>([first, second], pageable, 3)

        and:
        page.content*.id() == [first.id, second.id]
        page.content*.status() == [SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCELED]
        page.content*.customerId().every { it == customerId }
        page.totalElements == 3
    }

    def 'createSubscription - creates an active subscription starting today when currencies match'() {
        given:
        def request = new CreateSubscriptionRequest(customerId, planId)
        Subscription saved = null

        when:
        def response = subscriptionService.createSubscription(request)

        then:
        1 * customerService.findById(customerId) >> customer('CAD')
        1 * planService.findById(planId) >> plan('CAD', period)
        1 * subscriptionRepository.saveAndFlush(_ as Subscription) >> { Subscription s -> saved = s; s }

        and:
        saved.status == SubscriptionStatus.ACTIVE
        saved.currentSubscriptionPeriod == 1

        and:
        response.status() == SubscriptionStatus.ACTIVE
        response.customerId() == customerId
        response.planId() == planId
        response.startDate() == TODAY
        response.currentPeriodEnd() == expectedEnd

        where:
        period                | expectedEnd
        BillingPeriod.MONTHLY | LocalDate.of(2026, 2, 28)
        BillingPeriod.YEARLY  | LocalDate.of(2027, 1, 31)
    }

    def 'createSubscription - compares currencies ignoring case'() {
        when:
        def response = subscriptionService.createSubscription(new CreateSubscriptionRequest(customerId, planId))

        then:
        1 * customerService.findById(customerId) >> customer('cad')
        1 * planService.findById(planId) >> plan('CAD', BillingPeriod.MONTHLY)
        1 * subscriptionRepository.saveAndFlush(_ as Subscription) >> { Subscription s -> s }

        and:
        response.status() == SubscriptionStatus.ACTIVE
    }

    def 'createSubscription - throws CurrencyConversionException when customer and plan currencies differ'() {
        when:
        subscriptionService.createSubscription(new CreateSubscriptionRequest(customerId, planId))

        then:
        1 * customerService.findById(customerId) >> customer('CAD')
        1 * planService.findById(planId) >> plan('BRL', BillingPeriod.MONTHLY)
        0 * subscriptionRepository._

        and:
        def ex = thrown(CurrencyConversionException)
        ex.message == 'Currency conversion not supported'
    }

    def 'createSubscription - propagates CustomerNotFoundException without looking up the plan'() {
        given:
        def notFound = new CustomerNotFoundException('not found')

        when:
        subscriptionService.createSubscription(new CreateSubscriptionRequest(customerId, planId))

        then:
        1 * customerService.findById(customerId) >> { throw notFound }
        0 * planService._
        0 * subscriptionRepository._

        and:
        thrown(CustomerNotFoundException)
    }

    def 'createSubscription - propagates PlanNotFoundException without saving'() {
        when:
        subscriptionService.createSubscription(new CreateSubscriptionRequest(customerId, planId))

        then:
        1 * customerService.findById(customerId) >> customer('CAD')
        1 * planService.findById(planId) >> { throw new PlanNotFoundException('not found') }
        0 * subscriptionRepository._

        and:
        thrown(PlanNotFoundException)
    }

    def 'createSubscription - throws ActiveSubscriptionExistsException when the active subscription unique index is violated'() {
        given:
        def dbException = new DataIntegrityViolationException('duplicate key',
                new ConstraintViolationException('duplicate key', new SQLException(), 'uq_subscription_customer_active'))

        when:
        subscriptionService.createSubscription(new CreateSubscriptionRequest(customerId, planId))

        then:
        1 * customerService.findById(customerId) >> customer('CAD')
        1 * planService.findById(planId) >> plan('CAD', BillingPeriod.MONTHLY)
        1 * subscriptionRepository.saveAndFlush(_ as Subscription) >> { throw dbException }

        and:
        def ex = thrown(ActiveSubscriptionExistsException)
        ex.message == 'Customer already has an active subscription'
        ex.cause.is(dbException)
    }

    def 'createSubscription - rethrows the original exception when a different constraint is violated'() {
        given:
        def dbException = new DataIntegrityViolationException('fk violation',
                new ConstraintViolationException('fk violation', new SQLException(), 'fk_subscription_plan'))

        when:
        subscriptionService.createSubscription(new CreateSubscriptionRequest(customerId, planId))

        then:
        1 * customerService.findById(customerId) >> customer('CAD')
        1 * planService.findById(planId) >> plan('CAD', BillingPeriod.MONTHLY)
        1 * subscriptionRepository.saveAndFlush(_ as Subscription) >> { throw dbException }

        and:
        def ex = thrown(DataIntegrityViolationException)
        ex.is(dbException)
    }

    def 'cancelSubscription - cancels and saves the subscription'() {
        given:
        def id = UUID.randomUUID()
        def subscription = subscription(id, BillingPeriod.MONTHLY, TODAY)

        when:
        def response = subscriptionService.cancelSubscription(id)

        then:
        1 * subscriptionRepository.findById(id) >> Optional.of(subscription)

        then:
        1 * subscriptionRepository.saveAndFlush({ Subscription s -> s.is(subscription) && s.status == SubscriptionStatus.CANCELED })

        and:
        response.id() == id
        response.status() == SubscriptionStatus.CANCELED
        response.currentPeriodEnd() == LocalDate.of(2026, 2, 28)
    }

    def 'cancelSubscription - throws SubscriptionNotFoundException when the subscription does not exist'() {
        given:
        def id = UUID.randomUUID()

        when:
        subscriptionService.cancelSubscription(id)

        then:
        1 * subscriptionRepository.findById(id) >> Optional.empty()
        0 * subscriptionRepository.saveAndFlush(_)

        and:
        thrown(SubscriptionNotFoundException)
    }

    private CustomerResponse customer(String currency) {
        new CustomerResponse(customerId, 'William', 'william@test.com', currency, NOW)
    }

    private PlanResponse plan(String currency, BillingPeriod period) {
        new PlanResponse(planId, 'Basic', 9.99G, currency, period, NOW)
    }

    // Subscription has no setters for id/createdAt (assigned by Hibernate/DB), so set the fields directly
    private Subscription subscription(UUID id, BillingPeriod period, LocalDate start) {
        def subscription = new Subscription(customerId, planId, period, start)
        subscription.@id = id
        subscription.@createdAt = NOW
        subscription
    }
}
