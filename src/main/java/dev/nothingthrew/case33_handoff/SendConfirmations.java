package dev.nothingthrew.case33_handoff;

import org.springframework.kafka.annotation.KafkaListener;

// Deliberately not a @Component: a Kafka listener would start in every other case's tests and look for a broker.
// This case's tests add it with @Import. On a slide it would be an ordinary @Component.
public class SendConfirmations {

    private final ConfirmationMailer mailer;

    SendConfirmations(ConfirmationMailer mailer) {
        this.mailer = mailer;
    }

    @KafkaListener(id = "confirmations", topics = "orders.confirmed")
    public void on(String orderId) {
        mailer.send(orderId);   // @Async: returns at once, and so does the listener
    }
}
