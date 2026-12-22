package dev.nothingthrew.case30_failingrecord;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;

/** Stands in for a warehouse system that can be down. It remembers every attempt and what it reserved. */
@Component("case30Warehouse")
public class Warehouse {

    public record Attempt(String orderId, long atNanos) {
    }

    private final List<Attempt> attempts = new CopyOnWriteArrayList<>();
    private final List<String> reserved = new CopyOnWriteArrayList<>();
    private volatile boolean down;

    public void reserveStockFor(String orderId) {
        attempts.add(new Attempt(orderId, System.nanoTime()));
        if (down) {
            throw new IllegalStateException("warehouse is down");
        }
        reserved.add(orderId);
    }

    public void goDown() {
        down = true;
    }

    public void comeBack() {
        down = false;
    }

    public void reset() {
        down = false;
        attempts.clear();
        reserved.clear();
    }

    public List<Attempt> attempts() {
        return List.copyOf(attempts);
    }

    public long attemptsFor(String orderId) {
        return attempts
                .stream()
                .filter(attempt -> attempt.orderId().equals(orderId))
                .count();
    }

    public List<String> reserved() {
        return List.copyOf(reserved);
    }
}
