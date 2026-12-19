package dev.nothingthrew.case2_joinedsettings;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** The callee. Every method declares the transaction it wants and reports the one it got. */
@Service
public class StockService {

    private final TransactionProbe probe;

    StockService(TransactionProbe probe) {
        this.probe = probe;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public TransactionSettings countStock() {
        return probe.ask();
    }

    @Transactional(readOnly = true)
    public TransactionSettings lookUpPrice() {
        return probe.ask();
    }

    @Transactional
    public TransactionSettings reserve() {
        return probe.ask();
    }

    @Transactional(timeout = 1)
    public TransactionSettings slowRecount() throws InterruptedException {
        Thread.sleep(1_500);   // longer than the one-second timeout
        return probe.ask();
    }
}
