package io.github.paulzzrx.eventtickets.dto;

import io.github.paulzzrx.eventtickets.entity.Event;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EventResponse(
        Long id,
        String name,
        String venue,
        LocalDateTime startsAt,
        int capacity,
        int ticketsSold,
        int availableTickets,
        BigDecimal price,
        String status) {

    public static EventResponse from(Event event) {
        return new EventResponse(
                event.getId(),
                event.getName(),
                event.getVenue(),
                event.getStartsAt(),
                event.getCapacity(),
                event.getTicketsSold(),
                event.getAvailableTickets(),
                event.getPrice(),
                event.getStatus().name());
    }
}
