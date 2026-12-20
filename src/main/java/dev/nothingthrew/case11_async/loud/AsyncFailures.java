package dev.nothingthrew.case11_async.loud;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stands in for whatever should be told about a failure: an alert, a metric, a table. */
public class AsyncFailures {

    private final List<String> failures = new CopyOnWriteArrayList<>();

    void record(String failure) {
        failures.add(failure);
    }

    public List<String> all() {
        return List.copyOf(failures);
    }

    public void clear() {
        failures.clear();
    }
}
