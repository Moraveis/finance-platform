package dev.moraveis.billingservice.plan;

import java.time.LocalDate;

public enum BillingPeriod {

    MONTHLY {
        @Override
        public LocalDate advance(LocalDate date, int periods) {
            return date.plusMonths(periods);
        }
    },

    YEARLY {
        @Override
        public LocalDate advance(LocalDate date, int periods) {
            return date.plusYears(periods);
        }
    };

    public abstract LocalDate advance(LocalDate date, int periods);
}
