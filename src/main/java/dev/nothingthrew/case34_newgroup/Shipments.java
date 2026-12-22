package dev.nothingthrew.case34_newgroup;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;

/** Stands in for the shipping system. It remembers which orders it was asked to ship. */
@Component
public class Shipments {

    private final List<String> shipped = new CopyOnWriteArrayList<>();

    public void ship(String orderId) {
        shipped.add(orderId);
    }

    public List<String> shipped() {
        return List.copyOf(shipped);
    }

    public void reset() {
        shipped.clear();
    }
}
