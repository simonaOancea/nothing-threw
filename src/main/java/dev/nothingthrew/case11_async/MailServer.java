package dev.nothingthrew.case11_async;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/** Stands in for a mail server that can be down. It counts every attempt and remembers what it delivered. */
@Component
public class MailServer {

    private final List<String> delivered = new CopyOnWriteArrayList<>();
    private final AtomicInteger attempts = new AtomicInteger();
    private volatile boolean down;
    private volatile String lastThread;

    public void deliver(String message) {
        lastThread = Thread
                .currentThread()
                .getName();
        attempts.incrementAndGet();
        if (down) {
            throw new IllegalStateException("mail server is down");
        }
        delivered.add(message);
    }

    public void goDown() {
        down = true;
    }

    public void reset() {
        down = false;
        attempts.set(0);
        delivered.clear();
        lastThread = null;
    }

    public int attempts() {
        return attempts.get();
    }

    public List<String> delivered() {
        return List.copyOf(delivered);
    }

    public String lastThread() {
        return lastThread;
    }
}
