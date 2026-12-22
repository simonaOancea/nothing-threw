package dev.nothingthrew.case32_failedsend.insidetransaction;

import org.springframework.stereotype.Component;

/** Stands in for a payment provider that can decline. */
@Component("case32Payments")
public class Payments {

    private volatile boolean declining;

    public void charge(String customer, int total) {
        if (declining) {
            throw new IllegalStateException("payment declined");
        }
    }

    public void startDeclining() {
        declining = true;
    }

    public void reset() {
        declining = false;
    }
}
