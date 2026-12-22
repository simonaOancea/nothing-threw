package dev.nothingthrew.leads_dropped.kafka;

import dev.nothingthrew.leads_dropped.kafka.Invoices.OrderPlaced;
import org.springframework.kafka.annotation.KafkaListener;

// A listener for JSON records. Deliberately not a @Component: a Kafka listener would start in every other
// case's tests and look for a broker.
public class InvoiceOrders {

    private final Invoices invoices;

    InvoiceOrders(Invoices invoices) {
        this.invoices = invoices;
    }

    @KafkaListener(id = "invoicing", topics = "orders.placed.json")
    public void on(OrderPlaced order) {
        invoices.invoice(order);
    }
}
