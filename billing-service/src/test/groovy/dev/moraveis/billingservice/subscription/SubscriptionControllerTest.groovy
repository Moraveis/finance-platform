package dev.moraveis.billingservice.subscription

import dev.moraveis.billingservice.customer.CustomerNotFoundException
import dev.moraveis.billingservice.plan.PlanNotFoundException
import org.spockframework.spring.SpringBean
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(SubscriptionController)
class SubscriptionControllerTest extends Specification {

    static final String BASE_URL = '/api/v1/subscriptions'

    @Autowired
    MockMvc mvc

    @SpringBean
    SubscriptionService subscriptionService = Mock()

    UUID customerId = UUID.randomUUID()
    UUID planId = UUID.randomUUID()

    def 'POST - returns 201 with a Location header for the new subscription'() {
        given:
        def response = response(UUID.randomUUID(), SubscriptionStatus.ACTIVE)

        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON).content(body(customerId, planId)))

        then:
        1 * subscriptionService.createSubscription(new CreateSubscriptionRequest(customerId, planId)) >> response

        and:
        result.andExpect(status().isCreated())
                .andExpect(header().string('Location', "http://localhost$BASE_URL/${response.id()}"))
                .andExpect(jsonPath('$.id').value(response.id().toString()))
                .andExpect(jsonPath('$.status').value('ACTIVE'))
                .andExpect(jsonPath('$.startDate').value('2026-01-31'))
                .andExpect(jsonPath('$.currentPeriodEnd').value('2026-02-28'))
    }

    def 'POST - returns 400 when #field is missing'() {
        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON).content(json))

        then:
        0 * subscriptionService._

        and:
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath('$.detail').value('Request validation failed.'))
                .andExpect(jsonPath("\$.errors.$field").exists())

        where:
        field        | json
        'customerId' | """{"planId":"${UUID.randomUUID()}"}"""
        'planId'     | """{"customerId":"${UUID.randomUUID()}"}"""
    }

    def 'POST - maps #exception.simpleName to #expectedStatus'() {
        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON).content(body(customerId, planId)))

        then:
        1 * subscriptionService.createSubscription(_) >> { throw error }

        and:
        result.andExpect(status().is(expectedStatus))
                .andExpect(jsonPath('$.detail').value(detail))
                .andExpect(jsonPath('$.instance').value(BASE_URL))

        where:
        error                                              | expectedStatus | detail
        new CurrencyConversionException('Currency conversion not supported') | 422 | 'Currency conversion not supported'
        new ActiveSubscriptionExistsException(null)        | 409            | 'Customer already has an active subscription.'
        new CustomerNotFoundException('Customer not found') | 404           | 'Customer not found'
        new PlanNotFoundException('Plan not found')        | 404            | 'Plan not found'

        exception = error.class
    }

    def 'GET by id - returns the subscription'() {
        given:
        def id = UUID.randomUUID()

        when:
        def result = mvc.perform(get("$BASE_URL/$id"))

        then:
        1 * subscriptionService.findById(id) >> response(id, SubscriptionStatus.ACTIVE)

        and:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.id').value(id.toString()))
                .andExpect(jsonPath('$.customerId').value(customerId.toString()))
    }

    def 'GET by id - returns 404 when the subscription does not exist'() {
        given:
        def id = UUID.randomUUID()

        when:
        def result = mvc.perform(get("$BASE_URL/$id"))

        then:
        1 * subscriptionService.findById(id) >> { throw new SubscriptionNotFoundException("Subscription with id $id not found") }

        and:
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath('$.detail').value("Subscription with id $id not found".toString()))
    }

    def 'GET by customer - returns a page of subscriptions'() {
        given:
        def pageable = PageRequest.of(0, 20)
        def subscriptions = [response(UUID.randomUUID(), SubscriptionStatus.CANCELED), response(UUID.randomUUID(), SubscriptionStatus.ACTIVE)]

        when:
        def result = mvc.perform(get("$BASE_URL/customer/$customerId"))

        then:
        1 * subscriptionService.findAllSubscriptionsByCustomerId(customerId, _) >> new PageImpl<>(subscriptions, pageable, 2)

        and:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.content.length()').value(2))
                .andExpect(jsonPath('$.content[0].status').value('CANCELED'))
                .andExpect(jsonPath('$.content[1].status').value('ACTIVE'))
    }

    def 'POST cancel - returns the canceled subscription'() {
        given:
        def id = UUID.randomUUID()

        when:
        def result = mvc.perform(post("$BASE_URL/$id/cancel"))

        then:
        1 * subscriptionService.cancelSubscription(id) >> response(id, SubscriptionStatus.CANCELED)

        and:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.status').value('CANCELED'))
    }

    def 'SubscriptionRenewException is mapped to 409 instead of a generic 500'() {
        given:
        def id = UUID.randomUUID()

        when:
        def result = mvc.perform(post("$BASE_URL/$id/cancel"))

        then:
        1 * subscriptionService.cancelSubscription(id) >> { throw new SubscriptionRenewException('Cannot renew a subscription that is canceled.') }

        and:
        result.andExpect(status().isConflict())
                .andExpect(jsonPath('$.detail').value('Cannot renew a subscription that is canceled.'))
                .andExpect(jsonPath('$.instance').value("$BASE_URL/$id/cancel".toString()))
    }

    private static String body(UUID customerId, UUID planId) {
        """{"customerId":"$customerId","planId":"$planId"}"""
    }

    private SubscriptionResponse response(UUID id, SubscriptionStatus status) {
        new SubscriptionResponse(id, status, LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28),
                customerId, planId, Instant.parse('2026-01-31T10:00:00Z'))
    }
}
