package dev.nothingthrew.case2_joinedsettings;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The caller. Its transaction is already running when the callee's method starts. */
@Service
public class CheckoutService {

    public interface Step {
        TransactionSettings run(StockService stock) throws Exception;
    }

    private final StockService stock;

    CheckoutService(StockService stock) {
        this.stock = stock;
    }

    @Transactional
    public TransactionSettings checkout(Step step) throws Exception {
        return step.run(stock);
    }

    @Transactional(readOnly = true)
    public TransactionSettings preview(Step step) throws Exception {
        return step.run(stock);
    }
}
