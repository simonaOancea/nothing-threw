package dev.nothingthrew.case9_renames;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;

/** Stands in for an e-mail or SMS gateway: it remembers what was sent. */
@Component
public class SentNotifications {

    private final List<String> sent = new CopyOnWriteArrayList<>();

    public void add(String message) {
        sent.add(message);
    }

    public List<String> all() {
        return List.copyOf(sent);
    }

    public void clear() {
        sent.clear();
    }
}
