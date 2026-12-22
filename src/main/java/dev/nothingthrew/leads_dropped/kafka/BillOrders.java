package dev.nothingthrew.leads_dropped.kafka;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.kafka.annotation.KafkaListener;

// A listener whose topic name has two letters swapped: "orders.piad". Deliberately not a @Component.
public class BillOrders {

    private final List<String> billed = new CopyOnWriteArrayList<>();

    @KafkaListener(id = "billing", topics = "orders.piad")
    public void on(String orderId) {
        billed.add(orderId);
    }

    public List<String> billed() {
        return List.copyOf(billed);
    }
}
