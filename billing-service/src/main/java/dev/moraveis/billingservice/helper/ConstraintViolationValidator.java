package dev.moraveis.billingservice.helper;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.function.Function;

public final class ConstraintViolationValidator {

    private ConstraintViolationValidator() {
    }

    public static RuntimeException translate(DataIntegrityViolationException ex, String constraintName,
                                             Function<Throwable, ? extends RuntimeException> toDomainException) {
        if(ex.getCause() instanceof ConstraintViolationException cve
        && constraintName.equals(cve.getConstraintName())) {
            return toDomainException.apply(ex);
        }
        return ex;
    }
}
