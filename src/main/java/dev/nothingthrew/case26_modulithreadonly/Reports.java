package dev.nothingthrew.case26_modulithreadonly;

import dev.nothingthrew.domain.OrderRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)   // a reporting service: it only reads
public class Reports {

    public record ReportRequested(String name, long orders) {
    }

    private final OrderRepository orders;
    private final ApplicationEventPublisher events;

    Reports(OrderRepository orders, ApplicationEventPublisher events) {
        this.orders = orders;
        this.events = events;
    }

    // Reads, then asks for the report to be mailed. Inherits readOnly = true from the class.
    public void requestOrderReport(String name) {
        events.publishEvent(new ReportRequested(name, orders.count()));
    }

    // The same in a read-write transaction.
    @Transactional
    public void requestOrderReportInAReadWriteTransaction(String name) {
        events.publishEvent(new ReportRequested(name, orders.count()));
    }
}
