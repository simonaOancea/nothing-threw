package dev.nothingthrew.case13_scheduling;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/** Stands in for a remote system that can stop answering, like a socket read without a timeout. */
@Component
public class SlowPartner {

    private final AtomicInteger downloads = new AtomicInteger();
    private volatile CountDownLatch answer = new CountDownLatch(0);
    private volatile boolean someoneIsWaiting;

    public void download() throws InterruptedException {
        someoneIsWaiting = true;
        answer.await();
        someoneIsWaiting = false;
        downloads.incrementAndGet();
    }

    public void stopAnswering() {
        answer = new CountDownLatch(1);
    }

    public void answerAgain() {
        answer.countDown();
    }

    public boolean someoneIsWaiting() {
        return someoneIsWaiting;
    }

    public int downloads() {
        return downloads.get();
    }
}
