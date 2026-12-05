package dev.moraveis.billingservice;

import dev.moraveis.billingservice.customer.CustomerNotFoundException;
import dev.moraveis.billingservice.customer.EmailAlreadyExistsException;
import dev.moraveis.billingservice.plan.PlanNotFoundException;
import dev.moraveis.billingservice.subscription.ActiveSubscriptionExistsException;
import dev.moraveis.billingservice.subscription.CurrencyConversionException;
import dev.moraveis.billingservice.subscription.SubscriptionNotFoundException;
import dev.moraveis.billingservice.subscription.SubscriptionRenewException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = ex.getBindingResult().getFieldErrors().stream().collect(Collectors.toMap(FieldError::getField, e -> Objects.requireNonNullElse(e.getDefaultMessage(), "invalid"), (a, b) -> a + "; " + b));

        ProblemDetail problem = ex.getBody();
        problem.setDetail("Request validation failed.");
        problem.setProperty("errors", errors);

        log.warn("Validation failed for fields: {}", errors.keySet());
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @ExceptionHandler(ActiveSubscriptionExistsException.class)
    public ProblemDetail handleActiveSubscriptionExists(ActiveSubscriptionExistsException ex, HttpServletRequest request) {
        log.warn("Customer already has an active subscription");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Customer already has an active subscription.");
        problem.setTitle("Customer already has an active subscription");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ProblemDetail handleEmailAlreadyExists(EmailAlreadyExistsException ex, HttpServletRequest request) {
        log.warn("Duplicate email rejected");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Email already exists.");
        problem.setTitle("Email already exists");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @ExceptionHandler({CustomerNotFoundException.class, PlanNotFoundException.class, SubscriptionNotFoundException.class})
    public ProblemDetail handleEntityNotFoundException(RuntimeException ex, HttpServletRequest request) {
        log.info(ex.getMessage());
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problemDetail.setInstance(URI.create(request.getRequestURI()));
        return problemDetail;
    }

    @ExceptionHandler(CurrencyConversionException.class)
    public ProblemDetail handleCurrencyConversionException(CurrencyConversionException ex, HttpServletRequest request) {
        log.info(ex.getMessage());
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
        problemDetail.setInstance(URI.create(request.getRequestURI()));
        return problemDetail;
    }

    @ExceptionHandler(SubscriptionRenewException.class)
    public ProblemDetail handleSubscriptionRenewException(SubscriptionRenewException ex, HttpServletRequest request) {
        log.info(ex.getMessage());
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problemDetail.setInstance(URI.create(request.getRequestURI()));
        return problemDetail;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleException(Exception exception, HttpServletRequest request) {
        log.error("Unexpected error", exception);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
