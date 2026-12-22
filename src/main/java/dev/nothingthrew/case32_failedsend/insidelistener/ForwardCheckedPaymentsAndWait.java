package dev.nothingthrew.case32_failedsend.insidelistener;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;

// The same listener, and this one waits for the broker's answer. A failed send is now a failed record.
// Deliberately not a @Component, for the same reason as ForwardCheckedPayments.
public class ForwardCheckedPaymentsAndWait {

    public static final String IN = "payments.received.waiting";

    private final KafkaTemplate<String, String> kafka;

    ForwardCheckedPaymentsAndWait(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @KafkaListener(id = "payment-check-waiting", topics = IN)
    public void on(String payment) {
        kafka
                .send(ForwardCheckedPayments.OUT, payment)
                .join();   // throws if the send failed
    }
}
