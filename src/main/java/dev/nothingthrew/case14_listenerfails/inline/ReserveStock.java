package dev.nothingthrew.case14_listenerfails.inline;

import dev.nothingthrew.case14_listenerfails.Warehouse;
import dev.nothingthrew.case14_listenerfails.inline.OrderService.OrderPlaced;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class ReserveStock {

    private final Warehouse warehouse;

    ReserveStock(Warehouse warehouse) {
        this.warehouse = warehouse;
    }

    @EventListener   // runs inside placeOrder(), in its transaction
    public void on(OrderPlaced event) {
        warehouse.reserveStockFor(event.orderId());
    }
}
