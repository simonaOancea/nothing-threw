package dev.nothingthrew.case8_modulith;

import dev.nothingthrew.case8_modulith.OrderCompletion.OrderCompleted;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
public class ReserveStock {

    private final Warehouse warehouse;

    ReserveStock(Warehouse warehouse) {
        this.warehouse = warehouse;
    }

    // After commit, on another thread, in a transaction of its own.
    @ApplicationModuleListener
    public void on(OrderCompleted event) {
        warehouse.reserve(event.orderId());   // throws while the warehouse is down
    }
}
