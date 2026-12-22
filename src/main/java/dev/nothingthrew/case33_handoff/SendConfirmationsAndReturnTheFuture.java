package dev.nothingthrew.case33_handoff;

import java.util.concurrent.CompletableFuture;

import org.springframework.kafka.annotation.KafkaListener;

// The documented way since Spring for Apache Kafka 3.2: the listener returns the Future to the container.
// Deliberately not a @Component, for the same reason as SendConfirmations.
public class SendConfirmationsAndReturnTheFuture {

    private final ConfirmationMailer mailer;

    SendConfirmationsAndReturnTheFuture(ConfirmationMailer mailer) {
        this.mailer = mailer;
    }

    @KafkaListener(id = "confirmations-future-returned", topics = "orders.confirmed.future-returned")
    public CompletableFuture<Void> on(String orderId) {
        return mailer.sendAndReport(orderId);
    }
}
