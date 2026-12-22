package dev.nothingthrew.case34_newgroup;

import org.springframework.kafka.annotation.KafkaListener;

// Deliberately not a @Component: a Kafka listener would start in every other case's tests and look for a broker.
// This case's tests add it with @Import. On a slide it would be an ordinary @Component.
public class ShipPaidOrders {

    private final Shipments shipments;

    ShipPaidOrders(Shipments shipments) {
        this.shipments = shipments;
    }

    @KafkaListener(id = "shipping", topics = "orders.paid")   // the id is also the consumer group
    public void on(String orderId) {
        shipments.ship(orderId);
    }
}
