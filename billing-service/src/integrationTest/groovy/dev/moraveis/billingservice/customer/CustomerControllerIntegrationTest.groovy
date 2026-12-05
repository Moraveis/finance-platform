package dev.moraveis.billingservice.customer

import dev.moraveis.billingservice.IntegrationSpec
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType

class CustomerControllerIntegrationTest extends IntegrationSpec {

    def baseUrl = '/api/v1/customers'

    def 'POST - create customer'() {
        given:
        def email = uniqueEmail()
        def request = new CreateCustomerRequest('William', email, 'CAD')

        when:
        def result = client.post().uri(baseUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(CustomerResponse)
                .returnResult()
        def created = result.responseBody

        then:
        created.id() != null
        created.name() == 'William'
        created.email() == email
        created.currency() == 'CAD'
        created.createdAt() != null
        result.responseHeaders.location.path == "$baseUrl/${created.id()}"
    }

    def 'POST - returns 409 when the email already exists (case-insensitive)'() {
        given:
        def email = uniqueEmail()
        createCustomer('CAD', email)

        expect:
        client.post().uri(baseUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateCustomerRequest('Other', email.toUpperCase(), 'USD'))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath('$.detail').isEqualTo('Email already exists.')
    }

    def 'POST - returns 400 for an invalid request'() {
        expect:
        client.post().uri(baseUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateCustomerRequest('', 'not-an-email', 'cad'))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath('$.errors.name').exists()
                .jsonPath('$.errors.email').exists()
                .jsonPath('$.errors.currency').exists()
    }

    def 'GET - customer by id'() {
        given:
        def customer = createCustomer('BRL')

        when:
        def response = client.get().uri(baseUrl + '/{id}', customer.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody(CustomerResponse)
                .returnResult()
                .responseBody

        then:
        response.id() == customer.id()
        response.email() == customer.email()
        response.currency() == 'BRL'
    }

    def 'GET - all customers'() {
        given:
        def before = totalElements(baseUrl)
        createCustomer()
        createCustomer()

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
