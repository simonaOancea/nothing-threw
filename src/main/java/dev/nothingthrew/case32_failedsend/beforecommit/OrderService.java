package dev.nothingthrew.case32_failedsend.beforecommit;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    public record OrderPlaced(long orderId, String customer) {
    }

    private final OrderRepository orders;
    private final ApplicationEventPublisher events;

    OrderService(OrderRepository orders, ApplicationEventPublisher events) {
        this.orders = orders;
        this.events = events;
    }

    @Transactional
    public Order placeOrder(String customer, int total) {
        Order order = orders.save(new Order(customer, total));
        events.publishEvent(new OrderPlaced(order.getId(), customer));
        return order;
    }
}
