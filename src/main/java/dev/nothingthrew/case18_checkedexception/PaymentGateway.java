package dev.nothingthrew.case18_checkedexception;

import org.springframework.stereotype.Component;

/** Stands in for a payment provider that can decline a card or be unreachable. */
@Component
public class PaymentGateway {

    private volatile boolean declining;
    private volatile boolean unreachable;

    public void charge(String customer, int amount) throws PaymentDeclinedException {
        if (unreachable) {
            throw new IllegalStateException("payment provider is unreachable");
        }
        if (declining) {
            throw new PaymentDeclinedException("card declined for " + customer);
        }
    }

    public void declineEverything() {
        declining = true;
    }

    public void becomeUnreachable() {
        unreachable = true;
    }

    public void reset() {
        declining = false;
        unreachable = false;
    }
}
