package io.github.paulzzrx.eventtickets.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import io.github.paulzzrx.eventtickets.dto.EventRequest;
import io.github.paulzzrx.eventtickets.dto.EventResponse;
import io.github.paulzzrx.eventtickets.entity.Event;
import io.github.paulzzrx.eventtickets.entity.Role;
import io.github.paulzzrx.eventtickets.entity.Ticket;
import io.github.paulzzrx.eventtickets.entity.TicketStatus;
import io.github.paulzzrx.eventtickets.entity.User;
import io.github.paulzzrx.eventtickets.exception.BusinessRuleException;
import io.github.paulzzrx.eventtickets.repository.EventRepository;
import io.github.paulzzrx.eventtickets.repository.TicketRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 10, 12, 0);

    @Mock
    private EventRepository eventRepository;
    @Mock
    private TicketRepository ticketRepository;

    private EventService eventService;
    private Event event;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        eventService = new EventService(eventRepository, ticketRepository, fixedClock);
        event = new Event("Conference", "Expo", NOW.plusDays(30), 100, new BigDecimal("150.00"));
        event.setId(1L);
        event.setTicketsSold(40);
    }

    @Test
    void update_capacityLowerThanTicketsSold_throwsBusinessRule() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        EventRequest request = new EventRequest("Conference", "Expo", NOW.plusDays(30), 30, new BigDecimal("150.00"));

        assertThatThrownBy(() -> eventService.update(1L, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("40 tickets already sold");
        assertThat(event.getCapacity()).isEqualTo(100);
    }

    @Test
    void cancel_marksEventCanceledAndRefundsActiveTickets() {
        User user = new User("Ana", "ana@example.com", "hash", Role.USER, NOW);
        Ticket first = new Ticket(event, user, 2, new BigDecimal("300.00"), NOW.minusDays(1));
        Ticket second = new Ticket(event, user, 1, new BigDecimal("150.00"), NOW.minusDays(1));
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(ticketRepository.findByEventIdAndStatus(1L, TicketStatus.ACTIVE)).thenReturn(List.of(first, second));

        EventResponse response = eventService.cancel(1L);

        assertThat(response.status()).isEqualTo("CANCELED");
        assertThat(first.getStatus()).isEqualTo(TicketStatus.REFUNDED);
        assertThat(second.getStatus()).isEqualTo(TicketStatus.REFUNDED);
        assertThat(second.getRefundedAt()).isEqualTo(NOW);
    }
}
