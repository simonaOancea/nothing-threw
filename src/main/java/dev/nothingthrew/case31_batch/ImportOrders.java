package dev.nothingthrew.case31_batch;

import java.util.List;

import org.springframework.kafka.annotation.KafkaListener;

// Deliberately not a @Component: a Kafka listener would start in every other case's tests and look for a broker.
// This case's tests add it with @Import. On a slide it would be an ordinary @Component.
public class ImportOrders {

    private final OrderImport orderImport;

    ImportOrders(OrderImport orderImport) {
        this.orderImport = orderImport;
    }

    @KafkaListener(id = "order-import", topics = "orders.imported", batch = "true")
    public void on(List<String> lines) {
        orderImport.importAll(lines);   // one bad line fails the whole batch
    }
}
