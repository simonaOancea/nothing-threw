package dev.nothingthrew.case6_notransaction.loud;

import dev.nothingthrew.case6_notransaction.Mailbox;
import dev.nothingthrew.case6_notransaction.loud.OrderImporter.OrderImported;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class SendConfirmationEmail {

    private final Mailbox mailbox;

    SendConfirmationEmail(Mailbox mailbox) {
        this.mailbox = mailbox;
    }

    // fallbackExecution = true, only so that the listener gets called and can complain.
    @TransactionalEventListener(fallbackExecution = true)
    public void on(OrderImported event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(event + " was published outside a transaction");
        }
        mailbox.send("confirmation for order " + event.orderId());
    }
}
