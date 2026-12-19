package dev.nothingthrew.case8_modulith;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

import org.springframework.stereotype.Component;

/** Stands in for a remote warehouse system. It can be down, and it can hang. */
@Component
public class Warehouse {

    private final List<Long> calls = new CopyOnWriteArrayList<>();
    private final List<Long> reserved = new CopyOnWriteArrayList<>();
    private volatile boolean down;
    private volatile CountDownLatch hanging = new CountDownLatch(0);

    public void reserve(long orderId) {
        calls.add(orderId);
        try {
            hanging.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (down) {
            throw new IllegalStateException("warehouse is down");
        }
        reserved.add(orderId);
    }

    public void goDown() {
        down = true;
    }

    public void comeBackUp() {
        down = false;
    }

    public void hang() {
        hanging = new CountDownLatch(1);
    }

    public void stopHanging() {
        hanging.countDown();
    }

    public List<Long> calls() {
        return List.copyOf(calls);
    }

    public List<Long> reserved() {
        return List.copyOf(reserved);
    }

    public void reset() {
        stopHanging();
        down = false;
        calls.clear();
        reserved.clear();
    }
}
