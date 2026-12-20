package dev.nothingthrew.case23_switches;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/** Stands in for a remote system that fails a number of times before it answers. */
@Component
public class FlakyPartner {

    private final AtomicInteger calls = new AtomicInteger();
    private volatile int failuresBeforeItAnswers;

    public String status() {
        if (calls.incrementAndGet() <= failuresBeforeItAnswers) {
            throw new IllegalStateException("partner did not answer");
        }
        return "UP";
    }

    public void failTheFirst(int times) {
        calls.set(0);
        failuresBeforeItAnswers = times;
    }

    public int calls() {
        return calls.get();
    }
}
