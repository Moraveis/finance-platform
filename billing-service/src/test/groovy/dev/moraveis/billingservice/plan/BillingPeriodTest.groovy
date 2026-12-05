package dev.moraveis.billingservice.plan

import spock.lang.Specification

import java.time.LocalDate

class BillingPeriodTest extends Specification {

    def 'advance - #period from #date by #periods period(s) is #expected'() {
        expect:
        period.advance(date, periods) == expected

        where:
        period                | date                      | periods || expected
        BillingPeriod.MONTHLY | LocalDate.of(2026, 1, 15) | 1       || LocalDate.of(2026, 2, 15)
        BillingPeriod.MONTHLY | LocalDate.of(2026, 1, 31) | 1       || LocalDate.of(2026, 2, 28)
        BillingPeriod.MONTHLY | LocalDate.of(2028, 1, 31) | 1       || LocalDate.of(2028, 2, 29)
        BillingPeriod.MONTHLY | LocalDate.of(2026, 1, 31) | 3       || LocalDate.of(2026, 4, 30)
        BillingPeriod.MONTHLY | LocalDate.of(2026, 11, 30)| 2       || LocalDate.of(2027, 1, 30)
        BillingPeriod.MONTHLY | LocalDate.of(2026, 1, 15) | 0       || LocalDate.of(2026, 1, 15)
        BillingPeriod.YEARLY  | LocalDate.of(2026, 6, 1)  | 1       || LocalDate.of(2027, 6, 1)
        BillingPeriod.YEARLY  | LocalDate.of(2028, 2, 29) | 1       || LocalDate.of(2029, 2, 28)
        BillingPeriod.YEARLY  | LocalDate.of(2028, 2, 29) | 4       || LocalDate.of(2032, 2, 29)
    }
}
