package dev.moraveis.billingservice.subscription

import dev.moraveis.billingservice.plan.BillingPeriod
import spock.lang.Specification

import java.time.LocalDate

class SubscriptionTest extends Specification {

    UUID customerId = UUID.randomUUID()
    UUID planId = UUID.randomUUID()

    def 'constructor - creates an active subscription in its first period'() {
        when:
        def subscription = new Subscription(customerId, planId, period, start)

        then:
        subscription.status == SubscriptionStatus.ACTIVE
        subscription.customerId == customerId
        subscription.planId == planId
        subscription.startDate == start
        subscription.currentSubscriptionPeriod == 1
        subscription.currentPeriodEnd == expectedEnd

        where:
        period                | start                     | expectedEnd
        BillingPeriod.MONTHLY | LocalDate.of(2026, 1, 15) | LocalDate.of(2026, 2, 15)
        BillingPeriod.MONTHLY | LocalDate.of(2026, 1, 31) | LocalDate.of(2026, 2, 28)
        BillingPeriod.YEARLY  | LocalDate.of(2028, 2, 29) | LocalDate.of(2029, 2, 28)
    }

    def 'renew - advances the period end from the start date so month-end dates do not drift'() {
        given:
        def subscription = new Subscription(customerId, planId, BillingPeriod.MONTHLY, LocalDate.of(2026, 1, 31))

        when:
        def first = subscription.renew(BillingPeriod.MONTHLY)

        then:
        first
        subscription.currentSubscriptionPeriod == 2
        subscription.currentPeriodEnd == LocalDate.of(2026, 3, 31)

        when:
        subscription.renew(BillingPeriod.MONTHLY)

        then:
        subscription.currentSubscriptionPeriod == 3
        subscription.currentPeriodEnd == LocalDate.of(2026, 4, 30)
    }

    def 'renew - advances a yearly subscription by one year'() {
        given:
        def subscription = new Subscription(customerId, planId, BillingPeriod.YEARLY, LocalDate.of(2026, 6, 1))

        when:
        subscription.renew(BillingPeriod.YEARLY)

        then:
        subscription.currentSubscriptionPeriod == 2
        subscription.currentPeriodEnd == LocalDate.of(2028, 6, 1)
    }

    def 'renew - throws SubscriptionRenewException when the subscription is canceled'() {
        given:
        def subscription = new Subscription(customerId, planId, BillingPeriod.MONTHLY, LocalDate.of(2026, 1, 15))
        subscription.cancel()

        when:
        subscription.renew(BillingPeriod.MONTHLY)

        then:
        def ex = thrown(SubscriptionRenewException)
        ex.message == 'Cannot renew a subscription that is canceled.'

        and: 'the subscription is left unchanged'
        subscription.currentSubscriptionPeriod == 1
        subscription.currentPeriodEnd == LocalDate.of(2026, 2, 15)
    }

    def 'cancel - marks the subscription as canceled and keeps the current period end'() {
        given:
        def subscription = new Subscription(customerId, planId, BillingPeriod.MONTHLY, LocalDate.of(2026, 1, 15))

        when:
        subscription.cancel()

        then:
        subscription.status == SubscriptionStatus.CANCELED
        subscription.currentPeriodEnd == LocalDate.of(2026, 2, 15)
    }
}
