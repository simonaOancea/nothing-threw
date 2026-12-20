package dev.nothingthrew.case18_checkedexception;

// A checked exception: it extends Exception, not RuntimeException.
public class PaymentDeclinedException extends Exception {

    public PaymentDeclinedException(String message) {
        super(message);
    }
}
