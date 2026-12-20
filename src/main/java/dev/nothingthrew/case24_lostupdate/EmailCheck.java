package dev.nothingthrew.case24_lostupdate;

import java.util.concurrent.CountDownLatch;

import org.springframework.stereotype.Component;

/** Stands in for a slow remote check of an email address. A test can hold it and let it go. */
@Component
public class EmailCheck {

    private volatile CountDownLatch gate = new CountDownLatch(0);
    private volatile boolean someoneIsWaiting;

    public void verify(String email) {
        someoneIsWaiting = true;
        try {
            gate.await();
        }
        catch (InterruptedException e) {
            Thread
                    .currentThread()
                    .interrupt();
        }
        someoneIsWaiting = false;
    }

    public void hold() {
        gate = new CountDownLatch(1);
    }

    public void letGo() {
        gate.countDown();
    }

    public boolean someoneIsWaiting() {
        return someoneIsWaiting;
    }
}
