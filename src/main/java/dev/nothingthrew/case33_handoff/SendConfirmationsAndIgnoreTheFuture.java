package dev.nothingthrew.case33_handoff;

import org.springframework.kafka.annotation.KafkaListener;

// The same, after the mailer was changed to return a Future. The listener does not read it.
// Deliberately not a @Component, for the same reason as SendConfirmations.
public class SendConfirmationsAndIgnoreTheFuture {

    private final ConfirmationMailer mailer;

    SendConfirmationsAndIgnoreTheFuture(ConfirmationMailer mailer) {
        this.mailer = mailer;
    }

    @KafkaListener(id = "confirmations-future-ignored", topics = "orders.confirmed.future-ignored")
    public void on(String orderId) {
        mailer.sendAndReport(orderId);
    }
}
