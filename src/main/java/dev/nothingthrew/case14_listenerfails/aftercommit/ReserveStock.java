package dev.nothingthrew.case14_listenerfails.aftercommit;

import dev.nothingthrew.case14_listenerfails.Warehouse;
import dev.nothingthrew.case14_listenerfails.aftercommit.OrderService.OrderPlaced;
import org.springframework.transaction.event.TransactionalEventListener;

// Deliberately not a @Component: case 9 keeps a checked-in list of every transactional listener in the
// application, and this case must not change it. This case's tests add the listener with @Import.
public class ReserveStock {

    private final Warehouse warehouse;

    ReserveStock(Warehouse warehouse) {
        this.warehouse = warehouse;
    }

    @TransactionalEventListener   // one word changed. Default phase: AFTER_COMMIT
    public void on(OrderPlaced event) {
        warehouse.reserveStockFor(event.orderId());
    }
}
