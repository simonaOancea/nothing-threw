package dev.nothingthrew.case32_failedsend.beforecommit;

import dev.nothingthrew.case32_failedsend.Topics;
import dev.nothingthrew.case32_failedsend.beforecommit.OrderService.OrderPlaced;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// Waits for the broker's answer before the commit. A failed send then rolls the order back.
// Deliberately not a @Component, for the same reason as the listener in "aftercommit".
public class AnnounceOrderPlaced {

    private final KafkaTemplate<String, String> kafka;

    AnnounceOrderPlaced(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void on(OrderPlaced event) {
        kafka
                .send(Topics.ORDERS_PLACED, event.orderId() + "," + event.customer())
                .join();   // throws if the send failed
    }
}
