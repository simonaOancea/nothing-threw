package dev.nothingthrew.case32_failedsend.waiting;

import dev.nothingthrew.case32_failedsend.Topics;
import dev.nothingthrew.case32_failedsend.waiting.OrderService.OrderPlaced;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.event.TransactionalEventListener;

// The same listener, and this one waits for the broker's answer.
// Deliberately not a @Component, for the same reason as the listener in "aftercommit".
public class AnnounceOrderPlaced {

    private final KafkaTemplate<String, String> kafka;

    AnnounceOrderPlaced(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @TransactionalEventListener   // default phase: AFTER_COMMIT
    public void on(OrderPlaced event) {
        kafka
                .send(Topics.ORDERS_PLACED, event.orderId() + "," + event.customer())
                .join();   // throws if the send failed
    }
}
