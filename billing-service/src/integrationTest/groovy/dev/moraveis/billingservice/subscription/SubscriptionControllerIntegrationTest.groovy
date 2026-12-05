package dev.moraveis.billingservice.subscription

import dev.moraveis.billingservice.IntegrationSpec
import dev.moraveis.billingservice.plan.BillingPeriod
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType

import java.time.Clock
import java.time.LocalDate

class SubscriptionControllerIntegrationTest extends IntegrationSpec {

    def baseUrl = '/api/v1/subscriptions'

    @Autowired
    Clock clock

    def 'POST - creates an active subscription starting today'() {
        given:
        def customer = createCustomer('CAD')
        def plan = createPlan('CAD', period)
        def today = LocalDate.now(clock)

        when:
        def result = client.post().uri(baseUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateSubscriptionRequest(customer.id(), plan.id()))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(SubscriptionResponse)
                .returnResult()
        def created = result.responseBody

        then:
        created.id() != null
        created.status() == SubscriptionStatus.ACTIVE
        created.customerId() == customer.id()
        created.planId() == plan.id()
        created.startDate() == today
        created.currentPeriodEnd() == period.advance(today, 1)
        result.responseHeaders.location.path == "$baseUrl/${created.id()}"

        where:
        period << [BillingPeriod.MONTHLY, BillingPeriod.YEARLY]
    }

    def 'POST - returns 409 when the customer already has an active subscription'() {
        given:
        def customer = createCustomer('CAD')
        subscribe(customer.id(), createPlan('CAD').id())

        expect:
        post(customer.id(), createPlan('CAD').id())
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath('$.detail').isEqualTo('Customer already has an active subscription.')
    }

    def 'POST - returns 422 when customer and plan currencies differ'() {
        expect:
        post(createCustomer('CAD').id(), createPlan('BRL').id())
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath('$.detail').isEqualTo('Currency conversion not supported')
    }

    def 'POST - returns 404 when the #missing does not exist'() {
        given:
        def customerId = missing == 'customer' ? UUID.randomUUID() : createCustomer().id()
        def planId = missing == 'plan' ? UUID.randomUUID() : createPlan().id()

        expect:
        post(customerId, planId).expectStatus().isNotFound()

        where:
        missing << ['customer', 'plan']
    }

    def 'POST - returns 400 when #field is missing'() {
        expect:
        client.post().uri(baseUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(json)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("\$.errors.$field").exists()

        where:
        field        | json
        'customerId' | """{"planId":"${UUID.randomUUID()}"}""".toString()
        'planId'     | """{"customerId":"${UUID.randomUUID()}"}""".toString()
    }

    def 'GET - subscription by id'() {
        given:
        def subscription = subscribe(createCustomer().id(), createPlan().id())

        when:
        def response = client.get().uri(baseUrl + '/{id}', subscription.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody(SubscriptionResponse)
                .returnResult()
                .responseBody

        then:
        response.id() == subscription.id()
        response.status() == SubscriptionStatus.ACTIVE
    }

    def 'GET - returns 404 for unknown id'() {
        expect:
        client.get().uri(baseUrl + '/{id}', UUID.randomUUID())
                .exchange()
                .expectStatus().isNotFound()
    }

    def 'GET - subscriptions by customer only returns that customer\'s subscriptions'() {
        given:
        def customer = createCustomer()
        def first = subscribe(customer.id(), createPlan().id())
        cancel(first.id())
        def second = subscribe(customer.id(), createPlan().id())
        subscribe(createCustomer().id(), createPlan().id())

        when:
        Map page = client.get().uri(baseUrl + '/customer/{id}', customer.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody(Map)
                .returnResult()
                .responseBody

        then:
        page.totalElements == 2
        (page.content*.id as Set) == [first.id().toString(), second.id().toString()] as Set
        page.content*.customerId.every { it == customer.id().toString() }
    }

    def 'POST cancel - cancels the subscription and allows a new one for the customer'() {
        given:
        def customer = createCustomer()
        def subscription = subscribe(customer.id(), createPlan().id())

        when:
        def canceled = cancel(subscription.id())

        then:
        canceled.id() == subscription.id()
        canceled.status() == SubscriptionStatus.CANCELED
        canceled.currentPeriodEnd() == subscription.currentPeriodEnd()

        and: 'the active-subscription constraint no longer blocks the customer'
        subscribe(customer.id(), createPlan().id()).status() == SubscriptionStatus.ACTIVE
    }

    def 'POST cancel - returns 404 for unknown id'() {
        expect:
        client.post().uri(baseUrl + '/{id}/cancel', UUID.randomUUID())
                .exchange()
                .expectStatus().isNotFound()
    }

    private post(UUID customerId, UUID planId) {
        client.post().uri(baseUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateSubscriptionRequest(customerId, planId))
                .exchange()
    }

    private SubscriptionResponse subscribe(UUID customerId, UUID planId) {
        post(customerId, planId)
                .expectStatus().isCreated()
                .expectBody(SubscriptionResponse)
                .returnResult()
                .responseBody
    }

    private SubscriptionResponse cancel(UUID id) {
        client.post().uri(baseUrl + '/{id}/cancel', id)
                .exchange()
                .expectStatus().isOk()
                .expectBody(SubscriptionResponse)
                .returnResult()
                .responseBody
    }
}
