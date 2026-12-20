package dev.nothingthrew.case29_otherthread;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class Confirmations {

    private final OrderRepository orders;
    private final Outbox outbox;

    Confirmations(OrderRepository orders, Outbox outbox) {
        this.orders = orders;
        this.outbox = outbox;
    }

    // Runs on another thread, so on another database connection. It cannot see what the caller has not committed.
    @Async
    public void sendFor(long orderId) {
        outbox.attempt();
        Order order = orders
                .findById(orderId)
                .orElseThrow();
        outbox.send("confirmation for order " + order.getId());
    }
}
