package dev.nothingthrew.case33_handoff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import dev.nothingthrew.case11_async.AsyncSwitchedOn;
import dev.nothingthrew.case11_async.MailServer;
import dev.nothingthrew.kafka.KafkaDefaults;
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
import org.springframework.core.env.Environment;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.MessageListenerContainer;

@KafkaTest
@Import({
        AsyncSwitchedOn.class,
        SendConfirmations.class,
        SendConfirmationsAndIgnoreTheFuture.class,
        SendConfirmationsAndReturnTheFuture.class})
@ExtendWith(OutputCaptureExtension.class)
class ListenerThatHandsTheWorkOverTest {

    static final String TOPIC = "orders.confirmed";
    static final String GROUP = "confirmations";
    static final String TOPIC_IGNORED = "orders.confirmed.future-ignored";
    static final String GROUP_IGNORED = "confirmations-future-ignored";
    static final String TOPIC_RETURNED = "orders.confirmed.future-returned";
    static final String GROUP_RETURNED = "confirmations-future-returned";

    @TestConfiguration
    static class Topics {

        @Bean
        NewTopic ordersConfirmed() {
            return onePartition(TOPIC);
        }

        @Bean
        NewTopic ordersConfirmedFutureIgnored() {
            return onePartition(TOPIC_IGNORED);
        }

        @Bean
        NewTopic ordersConfirmedFutureReturned() {
            return onePartition(TOPIC_RETURNED);
        }

        private static NewTopic onePartition(String name) {
            return TopicBuilder
                    .name(name)
                    .partitions(1)
                    .build();
        }
    }

    @Autowired
    MailServer mailServer;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @Autowired
    Environment environment;

    @BeforeEach
    void waitForTheListenersAndReset() {
        Listeners.awaitAssignment(listeners, GROUP);
        Listeners.awaitAssignment(listeners, GROUP_IGNORED);
        Listeners.awaitAssignment(listeners, GROUP_RETURNED);
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        Listeners.awaitIdle(kafka, GROUP_IGNORED, TOPIC_IGNORED);
        Listeners.awaitIdle(kafka, GROUP_RETURNED, TOPIC_RETURNED);
        mailServer.reset();
    }

    // The test a team would naturally write. It is green.
    @Test
    void whenTheMailServerIsUpTheConfirmationGoesOut() {
        kafka.send(TOPIC, "order-1");

        await().untilAsserted(() -> assertThat(mailServer.delivered()).containsExactly("confirmation order-1"));
    }

    @Test
    void failureOnTheOtherThreadComesAfterTheRecordCountsAsConsumed_oneAttemptAndOneLogLine(CapturedOutput output)
            throws InterruptedException {
        mailServer.goDown();

        long offset = kafka.send(TOPIC, "order-2");

        await().until(() -> Long.valueOf(offset + 1).equals(kafka.committedOffset(GROUP, TOPIC)));
        await().untilAsserted(() -> assertThat(output)
                .containsPattern("ERROR .* Unexpected exception occurred invoking async method: public void "
                        + "dev.nothingthrew.case33_handoff.ConfirmationMailer.send")
                .contains("IllegalStateException: mail server is down"));
        Thread.sleep(2_000);   // time for a second attempt, if there were one
        assertThat(mailServer.attempts()).isEqualTo(1);   // no retry: the error handler never saw a failure
        assertThat(mailServer.delivered()).isEmpty();
        assertThat(output).doesNotContain("DefaultErrorHandler");
    }

    // Case 11 again, with a listener in front: a Future nobody reads keeps the failure to itself.
    @Test
    void withAFutureNobodyReadsThereIsNotEvenALogLine(CapturedOutput output) throws InterruptedException {
        mailServer.goDown();

        long offset = kafka.send(TOPIC_IGNORED, "order-3");

        await().until(() -> Long.valueOf(offset + 1).equals(kafka.committedOffset(GROUP_IGNORED, TOPIC_IGNORED)));
        await().until(() -> mailServer.attempts() == 1);
        Thread.sleep(2_000);   // time for a log line or a second attempt, if there were one
        assertThat(mailServer.attempts()).isEqualTo(1);
        assertThat(mailServer.delivered()).isEmpty();
        assertThat(output).doesNotContain("mail server is down");
        assertThat(output).doesNotContain("ERROR");
    }

    // The documented way. The failure reaches the error handler, and from there on it is case 30:
    // ten attempts, one ERROR line, and the listener moves on.
    @Test
    void returningTheFutureHandsTheFailureToTheErrorHandler_tenAttemptsAndThenTheLogLineOfCase30(
            CapturedOutput output) throws InterruptedException {
        mailServer.goDown();

        long offset = kafka.send(TOPIC_RETURNED, "order-4");

        await()
                .atMost(Duration.ofSeconds(60))
                .untilAsserted(() -> assertThat(output)
                        .containsPattern("ERROR .* o.s.kafka.listener.DefaultErrorHandler +: Backoff "
                                + "FixedBackOffExecution\\[interval=0, currentAttempts=10, maxAttempts=9\\] exhausted "
                                + "for orders.confirmed.future-returned-0@" + offset));
        Thread.sleep(2_000);   // time for an eleventh attempt, if there were one
        assertThat(mailServer.attempts()).isEqualTo(10);
        assertThat(mailServer.delivered()).isEmpty();
    }

    // What differs from case 30: the group's offset moves past the record after the FIRST failed attempt,
    // while the other nine are still to come. A listener that stops in that window does not get the record back.
    //
    // This is listed in the README as a possible bug, not as part of the case. It is reported upstream as
    // https://github.com/spring-projects/spring-kafka/issues/5027 (open on 22 December 2026). If a later
    // version fixes it, this test fails, and that is the signal to delete it.
    @Test
    void returningTheFuture_theOffsetIsCommittedAfterTheFirstFailure_soAListenerStoppedDuringTheRetriesLosesTheRecord(
            CapturedOutput output) throws InterruptedException {
        mailServer.goDown();
        long offset = kafka.send(TOPIC_RETURNED, "order-5");

        await().until(() -> mailServer.attempts() >= 2);   // the retries are running
        assertThat(kafka.committedOffset(GROUP_RETURNED, TOPIC_RETURNED)).isEqualTo(offset + 1);
        MessageListenerContainer container = listeners.getListenerContainer(GROUP_RETURNED);
        container.stop();
        int attemptsBeforeTheStop = mailServer.attempts();
        assertThat(attemptsBeforeTheStop).isLessThan(10);

        mailServer.reset();   // the mail server is back, and its counters are at zero
        container.start();
        Listeners.awaitAssignment(listeners, GROUP_RETURNED);

        Thread.sleep(3_000);   // time for order-5 to be delivered again, if it were
        assertThat(mailServer.attempts()).isZero();
        assertThat(mailServer.delivered()).isEmpty();
        assertThat(output).doesNotContain("exhausted for orders.confirmed.future-returned-0@" + offset);
    }

    @Test
    void noKafkaPropertyIsSetInThisApplication() {
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment)).isEmpty();
    }
}
