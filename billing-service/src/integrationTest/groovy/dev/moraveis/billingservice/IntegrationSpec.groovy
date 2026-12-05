package dev.moraveis.billingservice

import dev.moraveis.billingservice.customer.CreateCustomerRequest
import dev.moraveis.billingservice.customer.CustomerResponse
import dev.moraveis.billingservice.plan.BillingPeriod
import dev.moraveis.billingservice.plan.CreatePlanRequest
import dev.moraveis.billingservice.plan.PlanResponse
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.client.RestTestClient
import org.testcontainers.postgresql.PostgreSQLContainer
import spock.lang.Specification

/**
 * Base class for integration specs: one shared PostgreSQL container and one cached Spring context.
 * Features must create the data they need instead of relying on rows left by other features.
 */
@AutoConfigureRestTestClient
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class IntegrationSpec extends Specification {

    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18")

    static {
        postgres.start()
    }

    @Autowired
    RestTestClient client

    protected static String uniqueEmail() {
        "user-${UUID.randomUUID()}@test.com"
    }

    protected CustomerResponse createCustomer(String currency = 'CAD', String email = uniqueEmail()) {
        client.post().uri('/api/v1/customers')
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateCustomerRequest('William', email, currency))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(CustomerResponse)
                .returnResult()
                .responseBody
    }

    protected PlanResponse createPlan(String currency = 'CAD', BillingPeriod period = BillingPeriod.MONTHLY,
                                      BigDecimal price = 10.0G) {
        client.post().uri('/api/v1/plans')
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreatePlanRequest('Test Plan', price, currency, period))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(PlanResponse)
                .returnResult()
                .responseBody
    }

    protected long totalElements(String url) {
        Map page = client.get().uri(url)
                .exchange()
                .expectStatus().isOk()
                .expectBody(Map)
                .returnResult()
                .responseBody
        page.totalElements as long
    }
}
