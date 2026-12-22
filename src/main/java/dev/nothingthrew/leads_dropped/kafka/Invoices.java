package dev.nothingthrew.leads_dropped.kafka;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;

/** Remembers which orders were invoiced. */
@Component
public class Invoices {

    public record OrderPlaced(long orderId, String customer) {
    }

    private final List<OrderPlaced> invoiced = new CopyOnWriteArrayList<>();

    public void invoice(OrderPlaced order) {
        invoiced.add(order);
    }

    public List<OrderPlaced> invoiced() {
        return List.copyOf(invoiced);
    }

    public void reset() {
        invoiced.clear();
    }
}
