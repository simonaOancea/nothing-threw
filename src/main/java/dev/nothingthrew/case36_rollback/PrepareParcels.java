package dev.nothingthrew.case36_rollback;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.kafka.annotation.KafkaListener;

// The consumer of the topic, with default settings. In real life it lives in another service.
// Deliberately not a @Component: a Kafka listener would start in every other case's tests and look for a broker.
public class PrepareParcels {

    private final List<String> prepared = new CopyOnWriteArrayList<>();

    @KafkaListener(id = "parcels", topics = OrderService.TOPIC)
    public void on(String order) {
        prepared.add(order);
    }

    public List<String> prepared() {
        return List.copyOf(prepared);
    }
}
