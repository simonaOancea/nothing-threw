package dev.nothingthrew.case6_notransaction;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;

/** Stands in for a mail server: it remembers what was sent. */
@Component
public class Mailbox {

    private final List<String> sent = new CopyOnWriteArrayList<>();

    public void send(String message) {
        sent.add(message);
    }

    public List<String> sent() {
        return List.copyOf(sent);
    }

    public void clear() {
        sent.clear();
    }
}
