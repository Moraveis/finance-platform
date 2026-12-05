package dev.moraveis.billingservice.plan

import org.spockframework.spring.SpringBean
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import spock.lang.Specification

import java.time.Instant

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(PlanController)
class PlanControllerTest extends Specification {

    static final String BASE_URL = '/api/v1/plans'

    @Autowired
    MockMvc mvc

    @SpringBean
    PlanService planService = Mock()

    def 'POST - returns 201 with a Location header for the new plan'() {
        given:
        def id = UUID.randomUUID()

        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON)
                .content(body('9.99')))

        then:
        1 * planService.createPlan(new CreatePlanRequest('Basic', 9.99G, 'CAD', BillingPeriod.MONTHLY)) >>
                new PlanResponse(id, 'Basic', 9.99G, 'CAD', BillingPeriod.MONTHLY, Instant.parse('2026-01-01T00:00:00Z'))

        and:
        result.andExpect(status().isCreated())
                .andExpect(header().string('Location', "http://localhost$BASE_URL/$id"))
                .andExpect(jsonPath('$.id').value(id.toString()))
                .andExpect(jsonPath('$.billingPeriod').value('MONTHLY'))
    }

    def 'POST - accepts a free plan with price 0'() {
        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON).content(body('0')))

        then:
        1 * planService.createPlan({ it.priceAmount() == 0G }) >>
                new PlanResponse(UUID.randomUUID(), 'Basic', 0G, 'CAD', BillingPeriod.MONTHLY, Instant.now())

        and:
        result.andExpect(status().isCreated())
    }

    def 'POST - rejects a negative price with a message that matches the rule'() {
        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON).content(body('-1')))

        then:
        0 * planService._

        and:
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath('$.errors.priceAmount').value('Price must be zero or greater'))
    }

    def 'POST - returns 400 for invalid #field'() {
        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON).content(json))

        then:
        0 * planService._

        and:
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("\$.errors.$field").exists())

        where:
        field           | json
        'name'          | '{"name":"","priceAmount":1,"currency":"CAD","billingPeriod":"MONTHLY"}'
        'currency'      | '{"name":"Basic","priceAmount":1,"currency":"cad","billingPeriod":"MONTHLY"}'
        'billingPeriod' | '{"name":"Basic","priceAmount":1,"currency":"CAD"}'
        'priceAmount'   | '{"name":"Basic","priceAmount":1.12345,"currency":"CAD","billingPeriod":"MONTHLY"}'
    }

    private static String body(String price) {
        """{"name":"Basic","priceAmount":$price,"currency":"CAD","billingPeriod":"MONTHLY"}"""
    }
}
