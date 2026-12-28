package io.github.paulzzrx.eventtickets.dto;

import io.github.paulzzrx.eventtickets.entity.Ticket;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TicketResponse(
        Long id,
        Long eventId,
        String eventName,
        LocalDateTime eventStartsAt,
        int quantity,
        BigDecimal totalPrice,
        String status,
        LocalDateTime purchasedAt,
        LocalDateTime refundedAt) {

    public static TicketResponse from(Ticket ticket) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getEvent().getId(),
                ticket.getEvent().getName(),
                ticket.getEvent().getStartsAt(),
                ticket.getQuantity(),
                ticket.getTotalPrice(),
                ticket.getStatus().name(),
                ticket.getPurchasedAt(),
                ticket.getRefundedAt());
    }
}
