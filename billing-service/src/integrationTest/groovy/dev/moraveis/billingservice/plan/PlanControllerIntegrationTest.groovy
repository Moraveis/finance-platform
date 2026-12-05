package dev.moraveis.billingservice.plan

import dev.moraveis.billingservice.IntegrationSpec
import org.springframework.http.MediaType

class PlanControllerIntegrationTest extends IntegrationSpec {

    def baseUrl = '/api/v1/plans'

    def 'POST - create plan'() {
        given:
        def request = new CreatePlanRequest('Test Plan', 10.0G, 'CAD', BillingPeriod.YEARLY)

        when:
        def result = client.post().uri(baseUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(PlanResponse)
                .returnResult()
        def created = result.responseBody

        then:
        created.id() != null
        created.name() == 'Test Plan'
        created.priceAmount() == 10.0G
        created.currency() == 'CAD'
        created.billingPeriod() == BillingPeriod.YEARLY
        created.createdAt() != null
        result.responseHeaders.location.path == "$baseUrl/${created.id()}"
    }

    def 'POST - accepts a free plan'() {
        expect:
        createPlan('CAD', BillingPeriod.MONTHLY, 0G).priceAmount() == 0G
    }

    def 'POST - returns 400 for a negative price'() {
        expect:
        client.post().uri(baseUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreatePlanRequest('Test Plan', -1G, 'CAD', BillingPeriod.MONTHLY))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath('$.errors.priceAmount').isEqualTo('Price must be zero or greater')
    }

    def 'GET - plan by id'() {
        given:
        def plan = createPlan('BRL', BillingPeriod.YEARLY, 99.90G)

        when:
        def response = client.get().uri(baseUrl + '/{id}', plan.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody(PlanResponse)
                .returnResult()
                .responseBody

        then:
        response.id() == plan.id()
        response.name() == 'Test Plan'
        response.priceAmount() == 99.90G
        response.currency() == 'BRL'
        response.billingPeriod() == BillingPeriod.YEARLY
    }

    def 'GET - all plans'() {
        given:
        def before = totalElements(baseUrl)
        createPlan()
        createPlan()

        expect:
        totalElements(baseUrl) == before + 2
    }

    def 'GET - returns 404 for unknown id'() {
        expect:
        client.get().uri(baseUrl + '/{id}', UUID.randomUUID())
                .exchange()
                .expectStatus().isNotFound()
    }

    def 'GET - returns 400 for malformed id'() {
        expect:
        client.get().uri(baseUrl + '/{id}', 'not-a-uuid')
                .exchange()
                .expectStatus().isBadRequest()
    }
}
