package dev.nothingthrew.case6_notransaction;

import dev.nothingthrew.case6_notransaction.OrderImporter.OrderImported;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class SendConfirmationEmail {

    private final Mailbox mailbox;

    SendConfirmationEmail(Mailbox mailbox) {
        this.mailbox = mailbox;
    }

    @TransactionalEventListener
    public void on(OrderImported event) {
        mailbox.send("confirmation for order " + event.orderId());
    }
}
