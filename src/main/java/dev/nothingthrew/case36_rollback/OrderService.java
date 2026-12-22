package dev.nothingthrew.case36_rollback;

import dev.nothingthrew.case32_failedsend.insidetransaction.Payments;
import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// The send sits inside the database transaction. Payments is the stand-in from case 32.
@Service
public class OrderService {

    public static final String TOPIC = "orders.placed";

    private final OrderRepository orders;
    private final KafkaTemplate<String, String> kafka;
    private final Payments payments;

    OrderService(OrderRepository orders, KafkaTemplate<String, String> kafka, Payments payments) {
        this.orders = orders;
        this.kafka = kafka;
        this.payments = payments;
    }

    // "transactionManager" is the JPA transaction manager. Naming it changes nothing while it is the only one.
    // With Kafka transactions switched on there are two, and @Transactional without a name no longer works.
    @Transactional("transactionManager")
    public Order placeOrder(String customer, int total) {
        Order order = orders.saveAndFlush(new Order(customer, total));
        kafka.send(TOPIC, order.getId() + "," + customer);
        payments.charge(customer, total);   // may throw, and then the order is rolled back
        return order;
    }
}
