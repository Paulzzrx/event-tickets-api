package io.github.paulzzrx.eventtickets.exception;

/** Becomes HTTP 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
