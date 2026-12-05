package dev.moraveis.billingservice.subscription;

public class ActiveSubscriptionExistsException extends RuntimeException {
    public ActiveSubscriptionExistsException(Throwable cause) {
        super("Customer already has an active subscription", cause);
    }
}
