package dev.nothingthrew.case32_failedsend.insidetransaction;

import dev.nothingthrew.case32_failedsend.Topics;
import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// The send sits inside the database transaction, between the save and the rest of the work.
@Service
public class OrderService {

    private final OrderRepository orders;
    private final KafkaTemplate<String, String> kafka;
    private final Payments payments;

    OrderService(OrderRepository orders, KafkaTemplate<String, String> kafka, Payments payments) {
        this.orders = orders;
        this.kafka = kafka;
        this.payments = payments;
    }

    @Transactional
    public Order placeOrder(String customer, int total) {
        Order order = orders.saveAndFlush(new Order(customer, total));
        kafka.send(Topics.ORDERS_PLACED, order.getId() + "," + customer);
        payments.charge(customer, total);   // may throw, and then the order is rolled back
        return order;
    }
}
