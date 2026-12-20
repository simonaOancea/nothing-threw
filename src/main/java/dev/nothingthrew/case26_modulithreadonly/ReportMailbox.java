package dev.nothingthrew.case26_modulithreadonly;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/** Stands in for a mail server that can be down. It counts every attempt and remembers what it sent. */
@Component
public class ReportMailbox {

    private final List<String> sent = new CopyOnWriteArrayList<>();
    private final AtomicInteger attempts = new AtomicInteger();
    private volatile boolean down;

    public void send(String report) {
        attempts.incrementAndGet();
        if (down) {
            throw new IllegalStateException("mail server is down");
        }
        sent.add(report);
    }

    public void goDown() {
        down = true;
    }

    public void reset() {
        down = false;
        attempts.set(0);
        sent.clear();
    }

    public int attempts() {
        return attempts.get();
    }

    public List<String> sent() {
        return List.copyOf(sent);
    }
}
