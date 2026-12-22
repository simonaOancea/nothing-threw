package dev.nothingthrew.case36_rollback;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.kafka.annotation.KafkaListener;

// The same consumer with one Kafka property: read only what a transaction has committed.
// Deliberately not a @Component, for the same reason as PrepareParcels.
public class PrepareParcelsForCommittedOrders {

    private final List<String> prepared = new CopyOnWriteArrayList<>();

    @KafkaListener(
            id = "parcels-read-committed",
            topics = OrderService.TOPIC,
            properties = "isolation.level=read_committed")
    public void on(String order) {
        prepared.add(order);
    }

    public List<String> prepared() {
        return List.copyOf(prepared);
    }
}
