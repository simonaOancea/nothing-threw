package dev.nothingthrew.case29_otherthread;

import dev.nothingthrew.case29_otherthread.OrderDesk.OrderPlaced;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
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
