package dev.nothingthrew.case14_listenerfails;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;

/** Stands in for a warehouse system that can be down. It remembers which orders it reserved stock for. */
@Component("case14Warehouse")
public class Warehouse {

    private final List<Long> reserved = new CopyOnWriteArrayList<>();
    private volatile boolean down;

    public void reserveStockFor(long orderId) {
        if (down) {
            throw new IllegalStateException("warehouse is down");
        }
        reserved.add(orderId);
    }

    public void goDown() {
        down = true;
    }

    public void reset() {
        down = false;
        reserved.clear();
    }

    public List<Long> reserved() {
        return List.copyOf(reserved);
    }
}
