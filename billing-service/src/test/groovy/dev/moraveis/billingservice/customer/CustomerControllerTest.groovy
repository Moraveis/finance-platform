package dev.moraveis.billingservice.customer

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

@WebMvcTest(CustomerController)
class CustomerControllerTest extends Specification {

    static final String BASE_URL = '/api/v1/customers'

    @Autowired
    MockMvc mvc

    @SpringBean
    CustomerService customerService = Mock()

    def 'POST - returns 201 with a Location header for the new customer'() {
        given:
        def id = UUID.randomUUID()

        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON)
                .content('{"name":"William","email":"william@test.com","currency":"CAD"}'))

        then:
        1 * customerService.createCustomer(new CreateCustomerRequest('William', 'william@test.com', 'CAD')) >>
                new CustomerResponse(id, 'William', 'william@test.com', 'CAD', Instant.parse('2026-01-01T00:00:00Z'))

        and:
        result.andExpect(status().isCreated())
                .andExpect(header().string('Location', "http://localhost$BASE_URL/$id"))
                .andExpect(jsonPath('$.id').value(id.toString()))
                .andExpect(jsonPath('$.email').value('william@test.com'))
    }

    def 'POST - returns 400 for invalid #field'() {
        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON).content(json))

        then:
        0 * customerService._

        and:
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath('$.detail').value('Request validation failed.'))
                .andExpect(jsonPath("\$.errors.$field").exists())

        where:
        field      | json
        'name'     | '{"name":" ","email":"william@test.com","currency":"CAD"}'
        'email'    | '{"name":"William","email":"not-an-email","currency":"CAD"}'
        'currency' | '{"name":"William","email":"william@test.com","currency":"CA"}'
        'currency' | '{"name":"William","email":"william@test.com","currency":"cad"}'
    }

    def 'POST - returns 409 when the email already exists'() {
        when:
        def result = mvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON)
                .content('{"name":"William","email":"william@test.com","currency":"CAD"}'))

        then:
        1 * customerService.createCustomer(_) >> { throw new EmailAlreadyExistsException(null) }

        and:
        result.andExpect(status().isConflict())
                .andExpect(jsonPath('$.detail').value('Email already exists.'))
    }
}
