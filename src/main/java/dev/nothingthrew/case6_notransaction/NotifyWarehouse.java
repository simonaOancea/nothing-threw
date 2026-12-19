package dev.nothingthrew.case6_notransaction;

import dev.nothingthrew.case6_notransaction.OrderImporter.OrderImported;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotifyWarehouse {

    private final Mailbox mailbox;

    NotifyWarehouse(Mailbox mailbox) {
        this.mailbox = mailbox;
    }

    @TransactionalEventListener(fallbackExecution = true)   // also runs when there is no transaction
    public void on(OrderImported event) {
        mailbox.send("warehouse note for order " + event.orderId());
    }
}
