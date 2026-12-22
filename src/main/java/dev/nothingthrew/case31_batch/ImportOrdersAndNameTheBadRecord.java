package dev.nothingthrew.case31_batch;

import java.util.List;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.BatchListenerFailedException;

// The documented way: tell the container which record of the batch failed.
// Deliberately not a @Component, for the same reason as ImportOrders.
public class ImportOrdersAndNameTheBadRecord {

    private final OrderImport orderImport;

    ImportOrdersAndNameTheBadRecord(OrderImport orderImport) {
        this.orderImport = orderImport;
    }

    @KafkaListener(id = "order-import-by-index", topics = "orders.imported.by-index", batch = "true")
    public void on(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            try {
                orderImport.importOne(lines.get(i));   // one transaction per line
            }
            catch (Exception e) {
                throw new BatchListenerFailedException("cannot import line " + i, e, i);
            }
        }
    }
}
