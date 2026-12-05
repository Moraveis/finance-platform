package dev.moraveis.billingservice.customer

import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import spock.lang.Specification
import spock.lang.Subject

import java.sql.SQLException
import java.time.Instant

class CustomerServiceTest extends Specification {

    CustomerRepository customerRepository = Mock()

    @Subject
    CustomerService customerService = new CustomerService(customerRepository)

    def 'findById - returns the customer when it exists'() {
        given:
        def id = UUID.randomUUID()
        def customer = customer(id, 'William', 'william@test.com', 'CAD')

        when:
        def response = customerService.findById(id)

        then:
        1 * customerRepository.findById(id) >> Optional.of(customer)

        and:
        response.id() == id
        response.name() == 'William'
        response.email() == 'william@test.com'
        response.currency() == 'CAD'
        response.createdAt() == customer.createdAt
    }

    def 'findById - throws CustomerNotFoundException when the customer does not exist'() {
        given:
        def id = UUID.randomUUID()

        when:
        customerService.findById(id)

        then:
        1 * customerRepository.findById(id) >> Optional.empty()

        and:
        def ex = thrown(CustomerNotFoundException)
        ex.message == "Customer with id $id not found"
    }

    def 'findAll - maps the repository page to a page of responses'() {
        given:
        def pageable = PageRequest.of(0, 2)
        def first = customer(UUID.randomUUID(), 'William', 'william@test.com', 'CAD')
        def second = customer(UUID.randomUUID(), 'Ana', 'ana@test.com', 'BRL')

        when:
        def page = customerService.findAll(pageable)

        then:
        1 * customerRepository.findAll(pageable) >> new PageImpl<>([first, second], pageable, 5)

        and:
        page.content*.id() == [first.id, second.id]
        page.content*.email() == ['william@test.com', 'ana@test.com']
        page.totalElements == 5
        page.number == 0
        page.size == 2
    }

    def 'findAll - returns an empty page when there are no customers'() {
        given:
        def pageable = PageRequest.of(0, 10)

        when:
        def page = customerService.findAll(pageable)

        then:
        1 * customerRepository.findAll(pageable) >> new PageImpl<Customer>([], pageable, 0)

        and:
        page.content.isEmpty()
        page.totalElements == 0
    }

    def 'createCustomer - saves a new customer built from the request and returns it'() {
        given:
        def request = new CreateCustomerRequest('William', 'william@test.com', 'CAD')
        def id = UUID.randomUUID()

        when:
        def response = customerService.createCustomer(request)

        then:
        1 * customerRepository.saveAndFlush({ Customer c ->
            c.id == null &&
                    c.name == 'William' &&
                    c.email == 'william@test.com' &&
                    c.currency == 'CAD'
        }) >> { Customer c -> withId(c, id) }

        and:
        response.id() == id
        response.name() == 'William'
        response.email() == 'william@test.com'
        response.currency() == 'CAD'
    }

    def 'createCustomer - throws EmailAlreadyExistsException when the email unique index is violated'() {
        given:
        def request = new CreateCustomerRequest('William', 'william@test.com', 'CAD')
        def dbException = new DataIntegrityViolationException('duplicate key',
                new ConstraintViolationException('duplicate key', new SQLException(), CustomerService.IDX_CUSTOMER_EMAIL_LOWER))

        when:
        customerService.createCustomer(request)

        then:
        1 * customerRepository.saveAndFlush(_ as Customer) >> { throw dbException }

        and:
        def ex = thrown(EmailAlreadyExistsException)
        ex.message == 'Email already exists'
        ex.cause.is(dbException)
    }

    def 'createCustomer - rethrows the original exception when a different constraint is violated'() {
        given:
        def request = new CreateCustomerRequest('William', 'william@test.com', 'CAD')
        def dbException = new DataIntegrityViolationException('other violation',
                new ConstraintViolationException('other violation', new SQLException(), constraintName))

        when:
        customerService.createCustomer(request)

        then:
        1 * customerRepository.saveAndFlush(_ as Customer) >> { throw dbException }

        and:
        def ex = thrown(DataIntegrityViolationException)
        ex.is(dbException)

        where:
        constraintName << ['customer_name_not_null', null]
    }

    def 'createCustomer - rethrows the original exception when the cause is not a ConstraintViolationException'() {
        given:
        def request = new CreateCustomerRequest('William', 'william@test.com', 'CAD')
        def dbException = new DataIntegrityViolationException('value too long', new RuntimeException('boom'))

        when:
        customerService.createCustomer(request)

        then:
        1 * customerRepository.saveAndFlush(_ as Customer) >> { throw dbException }

        and:
        def ex = thrown(DataIntegrityViolationException)
        ex.is(dbException)
    }

    private static Customer customer(UUID id, String name, String email, String currency) {
        withId(new Customer(name, email, currency), id)
    }

    // Customer has no setters for id/createdAt (assigned by Hibernate/DB), so set the fields directly
    private static Customer withId(Customer customer, UUID id) {
        customer.@id = id
        customer.@createdAt = Instant.parse('2026-01-01T00:00:00Z')
        customer
    }
}
