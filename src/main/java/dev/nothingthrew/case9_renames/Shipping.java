package dev.nothingthrew.case9_renames;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Shipping {

    // In the previous version of this code, trackingCode was called trackingNumber.
    public record OrderShipped(long orderId, String trackingCode) {
    }

    private final ApplicationEventPublisher events;

    Shipping(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Transactional
    public void ship(long orderId, String trackingCode) {
        events.publishEvent(new OrderShipped(orderId, trackingCode));
    }
}
