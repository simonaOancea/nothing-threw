package dev.nothingthrew.case29_otherthread;

import dev.nothingthrew.case29_otherthread.OrderDesk.OrderPlaced;
import org.springframework.transaction.event.TransactionalEventListener;

// Deliberately not a @Component: case 9 keeps a checked-in list of every transactional listener in the
// application, and this case must not change it. This case's tests add the listener with @Import.
public class ConfirmAfterCommit {

    private final Confirmations confirmations;

    ConfirmAfterCommit(Confirmations confirmations) {
        this.confirmations = confirmations;
    }

    @TransactionalEventListener   // after commit: now the other thread can see the order
    public void on(OrderPlaced event) {
        confirmations.sendFor(event.orderId());
    }
}
