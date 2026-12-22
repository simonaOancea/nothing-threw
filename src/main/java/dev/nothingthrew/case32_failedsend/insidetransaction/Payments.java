package dev.nothingthrew.case32_failedsend.insidetransaction;

import org.springframework.stereotype.Component;

/** Stands in for a payment provider that can decline, and that can take a while to answer. */
@Component("case32Payments")
public class Payments {

    private volatile boolean declining;
    private volatile long answerAfterMillis;

    public void charge(String customer, int total) {
        if (answerAfterMillis > 0) {
            try {
                Thread.sleep(answerAfterMillis);
            }
            catch (InterruptedException e) {
                Thread
                        .currentThread()
                        .interrupt();
            }
        }
        if (declining) {
            throw new IllegalStateException("payment declined");
        }
    }

    public void startDeclining() {
        declining = true;
    }

    public void answerAfter(long millis) {
        answerAfterMillis = millis;
    }

    public void reset() {
        declining = false;
        answerAfterMillis = 0;
    }
}
