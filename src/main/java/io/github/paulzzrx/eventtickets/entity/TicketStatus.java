package io.github.paulzzrx.eventtickets.entity;

/** ACTIVE = valid ticket. REFUNDED = canceled by the buyer or because the event was canceled. */
public enum TicketStatus {
    ACTIVE,
    REFUNDED
}
