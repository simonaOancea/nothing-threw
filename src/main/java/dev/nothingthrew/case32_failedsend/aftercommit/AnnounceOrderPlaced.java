package dev.nothingthrew.case32_failedsend.aftercommit;

import dev.nothingthrew.case32_failedsend.Topics;
import dev.nothingthrew.case32_failedsend.aftercommit.OrderService.OrderPlaced;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.event.TransactionalEventListener;

// Sends after the commit, so that no message goes out for an order that was rolled back.
// Deliberately not a @Component: case 9 keeps a checked-in list of every transactional listener in the
// application, and this case must not change it. This case's tests add the listener with @Import.
public class AnnounceOrderPlaced {

    private final KafkaTemplate<String, String> kafka;

    AnnounceOrderPlaced(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @TransactionalEventListener   // default phase: AFTER_COMMIT
    public void on(OrderPlaced event) {
        kafka.send(Topics.ORDERS_PLACED, event.orderId() + "," + event.customer());   // returns a CompletableFuture
    }
}
