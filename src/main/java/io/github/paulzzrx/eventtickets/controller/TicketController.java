package io.github.paulzzrx.eventtickets.controller;

import io.github.paulzzrx.eventtickets.dto.PurchaseRequest;
import io.github.paulzzrx.eventtickets.dto.TicketResponse;
import io.github.paulzzrx.eventtickets.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** USER only. authentication.getName() is the email stored in the JWT. */
@RestController
@Tag(name = "Tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping("/events/{eventId}/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Buy 1 to 5 tickets for an event (USER)")
    public TicketResponse buy(@PathVariable Long eventId, @Valid @RequestBody PurchaseRequest request,
                              Authentication authentication) {
        return ticketService.buy(authentication.getName(), eventId, request.quantity());
    }

    @GetMapping("/tickets/me")
    @Operation(summary = "List my tickets (USER)")
    public List<TicketResponse> myTickets(Authentication authentication) {
        return ticketService.findMyTickets(authentication.getName());
    }

    @PostMapping("/tickets/{id}/cancel")
    @Operation(summary = "Cancel my ticket and get a refund, up to 48h before the event (USER)")
    public TicketResponse cancel(@PathVariable Long id, Authentication authentication) {
        return ticketService.cancel(authentication.getName(), id);
    }
}
