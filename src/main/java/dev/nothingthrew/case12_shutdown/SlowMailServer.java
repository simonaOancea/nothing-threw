package dev.nothingthrew.case12_shutdown;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/** Stands in for a mail server that takes one second per mail. */
@Component
public class SlowMailServer {

    private final AtomicInteger started = new AtomicInteger();
    private final List<Integer> delivered = new CopyOnWriteArrayList<>();

    public void deliver(int reportNumber) throws InterruptedException {
        started.incrementAndGet();
        Thread.sleep(1_000);
        delivered.add(reportNumber);
    }

    public int started() {
        return started.get();
    }

    public List<Integer> delivered() {
        return List.copyOf(delivered);
    }
}
