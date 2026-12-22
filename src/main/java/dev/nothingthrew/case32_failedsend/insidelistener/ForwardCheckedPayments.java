package dev.nothingthrew.case32_failedsend.insidelistener;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;

// Reads a payment, and passes it on to the next topic. The send is not waited for.
// Deliberately not a @Component: a Kafka listener would start in every other case's tests and look for a broker.
public class ForwardCheckedPayments {

    public static final String IN = "payments.received";
    public static final String OUT = "payments.checked";

    private final KafkaTemplate<String, String> kafka;

    ForwardCheckedPayments(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @KafkaListener(id = "payment-check", topics = IN)
    public void on(String payment) {
        kafka.send(OUT, payment);   // returns a CompletableFuture, and the listener returns right after it
    }
}
