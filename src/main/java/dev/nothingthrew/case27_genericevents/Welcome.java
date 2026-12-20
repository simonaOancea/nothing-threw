package dev.nothingthrew.case27_genericevents;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.Order;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class Welcome {

    private final List<String> calls = new CopyOnWriteArrayList<>();

    @EventListener
    public void onCustomer(EntityCreated<Customer> event) {
        calls.add("onCustomer");
    }

    @EventListener
    public void onOrder(EntityCreated<Order> event) {
        calls.add("onOrder");
    }

    @EventListener
    public void onTypedCustomer(TypedEntityCreated<Customer> event) {
        calls.add("onTypedCustomer");
    }

    @EventListener
    public void onTypedOrder(TypedEntityCreated<Order> event) {
        calls.add("onTypedOrder");
    }

    public List<String> calls() {
        return List.copyOf(calls);
    }

    public void clear() {
        calls.clear();
    }
}
