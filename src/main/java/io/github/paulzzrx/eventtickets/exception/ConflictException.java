package io.github.paulzzrx.eventtickets.exception;

/** Becomes HTTP 409, e.g. sold out or email already registered. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
