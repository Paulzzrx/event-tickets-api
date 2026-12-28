package io.github.paulzzrx.eventtickets.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.paulzzrx.eventtickets.dto.TicketResponse;
import io.github.paulzzrx.eventtickets.entity.Event;
import io.github.paulzzrx.eventtickets.entity.EventStatus;
import io.github.paulzzrx.eventtickets.entity.Role;
import io.github.paulzzrx.eventtickets.entity.Ticket;
import io.github.paulzzrx.eventtickets.entity.TicketStatus;
import io.github.paulzzrx.eventtickets.entity.User;
import io.github.paulzzrx.eventtickets.exception.BusinessRuleException;
import io.github.paulzzrx.eventtickets.exception.ConflictException;
import io.github.paulzzrx.eventtickets.exception.NotFoundException;
import io.github.paulzzrx.eventtickets.repository.EventRepository;
import io.github.paulzzrx.eventtickets.repository.TicketRepository;
import io.github.paulzzrx.eventtickets.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    // "Now" is always 2027-01-10 12:00 in these tests.
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 10, 12, 0);
    private static final String EMAIL = "ana@example.com";

    @Mock
    private TicketRepository ticketRepository;
    @Mock
    private EventRepository eventRepository;
    @Mock
    private UserRepository userRepository;

    private TicketService ticketService;
    private User user;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        ticketService = new TicketService(ticketRepository, eventRepository, userRepository, fixedClock);
        user = new User("Ana", EMAIL, "hash", Role.USER, NOW);
        user.setId(1L);
    }

    private Event event(LocalDateTime startsAt, int capacity, int sold) {
        Event event = new Event("Rock Night", "Audio Club", startsAt, capacity, new BigDecimal("80.00"));
        event.setId(10L);
        event.setTicketsSold(sold);
        return event;
    }

    private void givenUserAndEvent(Event event) {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event));
    }

    @Test
    void buy_withAvailableSeats_createsTicketAndIncreasesTicketsSold() {
        Event event = event(NOW.plusDays(10), 100, 10);
        givenUserAndEvent(event);
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TicketResponse response = ticketService.buy(EMAIL, 10L, 3);

        assertThat(event.getTicketsSold()).isEqualTo(13);
        assertThat(response.quantity()).isEqualTo(3);
        assertThat(response.totalPrice()).isEqualByComparingTo("240.00");
        assertThat(response.status()).isEqualTo("ACTIVE");
    }

    @Test
    void buy_whenSoldOut_throwsConflict() {
        Event event = event(NOW.plusDays(10), 50, 50);
        givenUserAndEvent(event);

        assertThatThrownBy(() -> ticketService.buy(EMAIL, 10L, 1))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Event is sold out");
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void buy_moreThanAvailable_throwsConflictAndKeepsTicketsSold() {
        Event event = event(NOW.plusDays(10), 50, 48);
        givenUserAndEvent(event);

        assertThatThrownBy(() -> ticketService.buy(EMAIL, 10L, 3))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Only 2 tickets left");
        assertThat(event.getTicketsSold()).isEqualTo(48);
    }

    @Test
    void buy_pastEvent_throwsBusinessRule() {
        givenUserAndEvent(event(NOW.minusHours(1), 50, 0));

        assertThatThrownBy(() -> ticketService.buy(EMAIL, 10L, 1))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already started");
    }

    @Test
    void buy_canceledEvent_throwsBusinessRule() {
        Event event = event(NOW.plusDays(10), 50, 0);
        event.setStatus(EventStatus.CANCELED);
        givenUserAndEvent(event);

        assertThatThrownBy(() -> ticketService.buy(EMAIL, 10L, 1))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Event is canceled");
    }

    @Test
    void buy_unknownEvent_throwsNotFound() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(eventRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ticketService.buy(EMAIL, 99L, 1))
                .isInstanceOf(NotFoundException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6})
    void buy_quantityOutsideOneToFive_throwsBusinessRule(int quantity) {
        assertThatThrownBy(() -> ticketService.buy(EMAIL, 10L, quantity))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void cancel_moreThan48HoursBefore_refundsAndGivesSeatsBack() {
        Event event = event(NOW.plusDays(5), 100, 4);
        Ticket ticket = new Ticket(event, user, 4, new BigDecimal("320.00"), NOW.minusDays(1));
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(ticketRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(ticket));

        TicketResponse response = ticketService.cancel(EMAIL, 7L);

        assertThat(response.status()).isEqualTo("REFUNDED");
        assertThat(response.refundedAt()).isEqualTo(NOW);
        assertThat(event.getTicketsSold()).isZero();
    }

    @Test
    void cancel_lessThan48HoursBefore_throwsBusinessRule() {
        Event event = event(NOW.plusHours(47), 100, 2);
        Ticket ticket = new Ticket(event, user, 2, new BigDecimal("160.00"), NOW.minusDays(1));
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(ticketRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> ticketService.cancel(EMAIL, 7L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("48 hours");
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.ACTIVE);
        assertThat(event.getTicketsSold()).isEqualTo(2);
    }

    @Test
    void cancel_alreadyRefunded_throwsBusinessRule() {
        Event event = event(NOW.plusDays(5), 100, 0);
        Ticket ticket = new Ticket(event, user, 1, new BigDecimal("80.00"), NOW.minusDays(1));
        ticket.refund(NOW.minusHours(2));
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(ticketRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> ticketService.cancel(EMAIL, 7L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Ticket is already refunded");
    }

    @Test
    void cancel_ticketOfAnotherUser_throwsNotFound() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(ticketRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ticketService.cancel(EMAIL, 7L))
                .isInstanceOf(NotFoundException.class);
    }
}
