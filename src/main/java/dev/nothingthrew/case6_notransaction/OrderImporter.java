package dev.nothingthrew.case6_notransaction;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderImporter {

    public record OrderImported(long orderId) {
    }

    private final OrderRepository orders;
    private final ApplicationEventPublisher events;

    OrderImporter(OrderRepository orders, ApplicationEventPublisher events) {
        this.orders = orders;
        this.events = events;
    }

    // No @Transactional. save() commits in a short transaction of its own, then the event goes out.
    public Order importOrder(String customer, int total) {
        Order order = orders.save(new Order(customer, total));
        events.publishEvent(new OrderImported(order.getId()));
        return order;
    }

    @Transactional
    public Order importOrderInTransaction(String customer, int total) {
        Order order = orders.save(new Order(customer, total));
        events.publishEvent(new OrderImported(order.getId()));
        return order;
    }

    // Loud at the publisher: MANDATORY refuses to run unless the caller already has a transaction.
    @Transactional(propagation = Propagation.MANDATORY)
    public Order importOrderInCallersTransaction(String customer, int total) {
        Order order = orders.save(new Order(customer, total));
        events.publishEvent(new OrderImported(order.getId()));
        return order;
    }
}
