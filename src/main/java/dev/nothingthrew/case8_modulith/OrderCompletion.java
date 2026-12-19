package dev.nothingthrew.case8_modulith;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderCompletion {

    public record OrderCompleted(long orderId) {
    }

    private final ApplicationEventPublisher events;

    OrderCompletion(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Transactional
    public void complete(long orderId) {
        // The state change of the order would go here.
        events.publishEvent(new OrderCompleted(orderId));
    }
}
