package dev.nothingthrew.case13_scheduling;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.scheduling.annotation.Scheduled;

// Deliberately not a @Component, for the same reason as PartnerExport.
public class PaymentReminders {

    private final AtomicInteger runs = new AtomicInteger();

    @Scheduled(fixedDelay = 100)
    public void sendReminders() {
        runs.incrementAndGet();
    }

    public int runs() {
        return runs.get();
    }
}
