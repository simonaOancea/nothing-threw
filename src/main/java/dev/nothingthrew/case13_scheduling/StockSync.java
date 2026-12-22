package dev.nothingthrew.case13_scheduling;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.scheduling.annotation.Scheduled;

// The same as PaymentReminders, at a fixed rate instead of with a fixed delay.
// Deliberately not a @Component, for the same reason as PartnerExport.
public class StockSync {

    private final AtomicInteger runs = new AtomicInteger();

    @Scheduled(fixedRate = 100)
    public void sync() {
        runs.incrementAndGet();
    }

    public int runs() {
        return runs.get();
    }
}
