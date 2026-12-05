package dev.moraveis.billingservice.plan

import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import spock.lang.Specification
import spock.lang.Subject

import java.time.Instant

class PlanServiceTest extends Specification {

    PlanRepository planRepository = Mock()

    @Subject
    PlanService planService = new PlanService(planRepository)

    def 'findById - returns the plan when it exists'() {
        given:
        def id = UUID.randomUUID()
        def plan = plan(id, 'Basic', 9.99G, 'CAD', BillingPeriod.MONTHLY)

        when:
        def response = planService.findById(id)

        then:
        1 * planRepository.findById(id) >> Optional.of(plan)

        and:
        response.id() == id
        response.name() == 'Basic'
        response.priceAmount() == 9.99G
        response.currency() == 'CAD'
        response.billingPeriod() == BillingPeriod.MONTHLY
        response.createdAt() == plan.createdAt
    }

    def 'findById - throws PlanNotFoundException when the plan does not exist'() {
        given:
        def id = UUID.randomUUID()

        when:
        planService.findById(id)

        then:
        1 * planRepository.findById(id) >> Optional.empty()

        and:
        def ex = thrown(PlanNotFoundException)
        ex.message == "Plan with id $id not found"
    }

    def 'findAll - maps the repository page to a page of responses'() {
        given:
        def pageable = PageRequest.of(0, 2)
        def first = plan(UUID.randomUUID(), 'Basic', 9.99G, 'CAD', BillingPeriod.MONTHLY)
        def second = plan(UUID.randomUUID(), 'Pro', 99.00G, 'BRL', BillingPeriod.YEARLY)

        when:
        def page = planService.findAll(pageable)

        then:
        1 * planRepository.findAll(pageable) >> new PageImpl<>([first, second], pageable, 5)

        and:
        page.content*.id() == [first.id, second.id]
        page.content*.billingPeriod() == [BillingPeriod.MONTHLY, BillingPeriod.YEARLY]
        page.totalElements == 5
        page.number == 0
        page.size == 2
    }

    def 'findAll - returns an empty page when there are no plans'() {
        given:
        def pageable = PageRequest.of(0, 10)

        when:
        def page = planService.findAll(pageable)

        then:
        1 * planRepository.findAll(pageable) >> new PageImpl<Plan>([], pageable, 0)

        and:
        page.content.isEmpty()
        page.totalElements == 0
    }

    def 'createPlan - saves a new plan built from the request and returns it'() {
        given:
        def request = new CreatePlanRequest('Basic', 9.99G, 'CAD', BillingPeriod.MONTHLY)
        def id = UUID.randomUUID()

        when:
        def response = planService.createPlan(request)

        then:
        1 * planRepository.saveAndFlush({ Plan p ->
            p.id == null &&
                    p.name == 'Basic' &&
                    p.priceAmount == 9.99G &&
                    p.currency == 'CAD' &&
                    p.billingPeriod == BillingPeriod.MONTHLY
        }) >> { Plan p -> withId(p, id) }

        and:
        response.id() == id
        response.name() == 'Basic'
        response.priceAmount() == 9.99G
        response.currency() == 'CAD'
        response.billingPeriod() == BillingPeriod.MONTHLY
    }

    private static Plan plan(UUID id, String name, BigDecimal price, String currency, BillingPeriod period) {
        withId(new Plan(name, price, currency, period), id)
    }

    // Plan has no setters for id/createdAt (assigned by Hibernate/DB), so set the fields directly
    private static Plan withId(Plan plan, UUID id) {
        plan.@id = id
        plan.@createdAt = Instant.parse('2026-01-01T00:00:00Z')
        plan
    }
}
