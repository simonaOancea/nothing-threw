package dev.nothingthrew.case30_failingrecord;

import org.springframework.kafka.annotation.KafkaListener;

// Deliberately not a @Component: a Kafka listener would start in every other case's tests and look for a broker.
// This case's tests add it with @Import. On a slide it would be an ordinary @Component.
public class ReserveStock {

    private final Warehouse warehouse;

    ReserveStock(Warehouse warehouse) {
        this.warehouse = warehouse;
    }

    @KafkaListener(id = "warehouse", topics = "orders.placed")
    public void on(String orderId) {
        warehouse.reserveStockFor(orderId);   // the warehouse is down
    }
}
