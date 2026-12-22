package dev.nothingthrew.case31_batch;

import java.util.List;

import org.springframework.kafka.annotation.KafkaListener;

// The documented way, kept together with the reason for the batch: one transaction for all lines.
// Deliberately not a @Component, for the same reason as ImportOrders.
public class ImportOrdersInOneTransactionAndNameTheBadRecord {

    private final OrderImport orderImport;

    ImportOrdersInOneTransactionAndNameTheBadRecord(OrderImport orderImport) {
        this.orderImport = orderImport;
    }

    @KafkaListener(id = "order-import-one-tx", topics = "orders.imported.one-tx", batch = "true")
    public void on(List<String> lines) {
        orderImport.importAllAndNameTheBadLine(lines);   // throws BatchListenerFailedException with the index
    }
}
