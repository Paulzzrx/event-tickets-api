package io.github.paulzzrx.eventtickets.integration;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.paulzzrx.eventtickets.entity.Event;
import io.github.paulzzrx.eventtickets.entity.Role;
import io.github.paulzzrx.eventtickets.entity.User;
import io.github.paulzzrx.eventtickets.exception.ConflictException;
import io.github.paulzzrx.eventtickets.repository.EventRepository;
import io.github.paulzzrx.eventtickets.repository.UserRepository;
import io.github.paulzzrx.eventtickets.service.TicketService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

/** Many users try to buy the LAST seat at the same time: exactly one must win. */
class ConcurrentPurchaseIT extends AbstractPostgresIT {

    private static final int BUYERS = 8;

    @Autowired
    private TicketService ticketService;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private UserRepository userRepository;

    @Test
    void lastSeat_isSoldOnlyOnce() throws Exception {
        Event event = eventRepository.save(new Event("Last Seat", "Tiny Room",
                LocalDateTime.now().plusDays(5), 1, new BigDecimal("10.00")));
        List<String> emails = new ArrayList<>();
        for (int i = 0; i < BUYERS; i++) {
            String email = "buyer" + i + "@example.com";
            userRepository.save(new User("Buyer " + i, email, "hash", Role.USER, LocalDateTime.now()));
            emails.add(email);
        }

        CountDownLatch startSignal = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(BUYERS);
        List<Future<Boolean>> results = new ArrayList<>();
        for (String email : emails) {
            results.add(pool.submit(() -> {
                startSignal.await(); // everybody starts together
                try {
                    ticketService.buy(email, event.getId(), 1);
                    return true;
                } catch (ConflictException | ObjectOptimisticLockingFailureException ex) {
                    return false; // sold out, or lost the race on @Version
                }
            }));
        }
        startSignal.countDown();

        int successes = 0;
        for (Future<Boolean> result : results) {
            if (result.get(30, TimeUnit.SECONDS)) {
                successes++;
            }
        }
        pool.shutdown();

        assertThat(successes).isEqualTo(1);
        assertThat(eventRepository.findById(event.getId()).orElseThrow().getTicketsSold()).isEqualTo(1);
    }
}
