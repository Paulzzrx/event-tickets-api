package io.github.paulzzrx.eventtickets.dto;

public record LoginResponse(String token, String tokenType, long expiresInSeconds) {
}
