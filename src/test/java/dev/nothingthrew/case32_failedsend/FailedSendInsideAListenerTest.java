package dev.nothingthrew.case32_failedsend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import dev.nothingthrew.case30_failingrecord.deadletter.DeadLetterTopic;
import dev.nothingthrew.case32_failedsend.insidelistener.ForwardCheckedPayments;
import dev.nothingthrew.case32_failedsend.insidelistener.ForwardCheckedPaymentsAndWait;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;

// The same unanswered send, inside a Kafka listener that passes records on to the next topic.
// The application has the dead-letter topic of case 30, so a record that keeps failing should end up there.
// As in FailedSendTest, the outgoing topic has a size limit of 300 bytes, so the broker refuses a long record.
@KafkaTest
@Import({ForwardCheckedPayments.class, ForwardCheckedPaymentsAndWait.class, DeadLetterTopic.class})
@ExtendWith(OutputCaptureExtension.class)
class FailedSendInsideAListenerTest {

    static final String LONG_PAYMENT = "payment-7 " + "x".repeat(400);

    @TestConfiguration
    static class Topics {

        @Bean
        NewTopic paymentsReceived() {
            return onePartition(ForwardCheckedPayments.IN).build();
        }

        @Bean
        NewTopic paymentsReceivedDeadLetters() {
            return onePartition(ForwardCheckedPayments.IN + "-dlt").build();
        }

        @Bean
        NewTopic paymentsReceivedWaiting() {
            return onePartition(ForwardCheckedPaymentsAndWait.IN).build();
        }

        @Bean
        NewTopic paymentsReceivedWaitingDeadLetters() {
            return onePartition(ForwardCheckedPaymentsAndWait.IN + "-dlt").build();
        }

        @Bean
        NewTopic paymentsChecked() {
            return onePartition(ForwardCheckedPayments.OUT)
                    .config("max.message.bytes", "300")
                    .build();
        }

        private static TopicBuilder onePartition(String name) {
            return TopicBuilder
                    .name(name)
                    .partitions(1);
        }
    }

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @BeforeEach
    void waitForTheListeners() {
        Listeners.awaitAssignment(listeners, "payment-check");
        Listeners.awaitAssignment(listeners, "payment-check-waiting");
    }

    // The test a team would naturally write. It is green.
    @Test
    void paymentIsPassedOnToTheNextTopic() {
        kafka.send(ForwardCheckedPayments.IN, "payment-1");

        await().untilAsserted(() -> assertThat(kafka.valuesIn(ForwardCheckedPayments.OUT)).contains("payment-1"));
    }

    @Test
    void whenTheSendFailsTheConsumedRecordIsCommittedAndNeitherRetriesNorTheDeadLetterTopicSeeIt(
            CapturedOutput output) throws InterruptedException {
        long offset = kafka.send(ForwardCheckedPayments.IN, LONG_PAYMENT);

        await().until(() -> Long.valueOf(offset + 1).equals(kafka.committedOffset("payment-check", ForwardCheckedPayments.IN)));
        await().untilAsserted(() -> assertThat(output)
                .containsPattern("ERROR .* o.s.k.support.LoggingProducerListener +: Exception thrown when sending "
                        + "a message with key='null' and payload='payment-7 x")
                .contains("RecordTooLargeException"));
        Thread.sleep(2_000);   // time for a retry or a dead letter, if there were one
        assertThat(kafka.valuesIn(ForwardCheckedPayments.OUT)).doesNotContain(LONG_PAYMENT);
        assertThat(kafka.valuesIn(ForwardCheckedPayments.IN + "-dlt")).isEmpty();
        assertThat(output).doesNotContain("DefaultErrorHandler");
    }

    @Test
    void whenTheListenerWaitsForTheSendTheFailedRecordGoesThroughTheRetriesAndEndsInTheDeadLetterTopic() {
        long offset = kafka.send(ForwardCheckedPaymentsAndWait.IN, LONG_PAYMENT);

        await()
                .atMost(Duration.ofSeconds(60))
                .until(() -> Long.valueOf(offset + 1)
                        .equals(kafka.committedOffset("payment-check-waiting", ForwardCheckedPaymentsAndWait.IN)));
        assertThat(kafka.valuesIn(ForwardCheckedPaymentsAndWait.IN + "-dlt")).containsExactly(LONG_PAYMENT);
        assertThat(kafka.valuesIn(ForwardCheckedPayments.OUT)).doesNotContain(LONG_PAYMENT);
    }
}
