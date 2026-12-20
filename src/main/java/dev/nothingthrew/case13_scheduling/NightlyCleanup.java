package dev.nothingthrew.case13_scheduling;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.scheduling.annotation.Scheduled;

// Deliberately not a @Component, for the same reason as PartnerExport.
public class NightlyCleanup {

    private final AtomicInteger attempts = new AtomicInteger();

    @Scheduled(fixedDelay = 100)
    public void cleanUp() {
        attempts.incrementAndGet();
        throw new IllegalStateException("disk is full");
    }

    public int attempts() {
        return attempts.get();
    }
}
