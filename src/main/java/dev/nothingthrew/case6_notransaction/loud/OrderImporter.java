package dev.nothingthrew.case6_notransaction.loud;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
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
}
