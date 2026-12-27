package io.github.paulzzrx.eventtickets.exception;

/** Becomes HTTP 422: the request is valid JSON, but a business rule forbids it. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
