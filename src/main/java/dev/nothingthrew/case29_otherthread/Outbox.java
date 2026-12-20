package dev.nothingthrew.case29_otherthread;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/** Stands in for a mail server. It remembers what was sent and how often someone tried. */
@Component
public class Outbox {

    private final List<String> sent = new CopyOnWriteArrayList<>();
    private final AtomicInteger attempts = new AtomicInteger();

    public void attempt() {
        attempts.incrementAndGet();
    }

    public void send(String message) {
        sent.add(message);
    }

    public void clear() {
        sent.clear();
        attempts.set(0);
    }

    public List<String> sent() {
        return List.copyOf(sent);
    }

    public int attempts() {
        return attempts.get();
    }
}
