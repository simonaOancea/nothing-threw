package dev.nothingthrew.case14_listenerfails.beforecommit;

import dev.nothingthrew.case14_listenerfails.Warehouse;
import dev.nothingthrew.case14_listenerfails.beforecommit.OrderService.OrderPlaced;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ReserveStock {

    private final Warehouse warehouse;

    ReserveStock(Warehouse warehouse) {
        this.warehouse = warehouse;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void on(OrderPlaced event) {
        warehouse.reserveStockFor(event.orderId());
    }
}
