package dev.nothingthrew.case30_failingrecord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;

import dev.nothingthrew.case30_failingrecord.Warehouse.Attempt;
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

// A listener whose work fails, with every Kafka setting at its default.
@KafkaTest
@Import(ReserveStock.class)
@ExtendWith(OutputCaptureExtension.class)
class RecordThatKeepsFailingTest {

    static final String TOPIC = "orders.placed";
    static final String GROUP = "warehouse";

    @TestConfiguration
    static class Topics {

        @Bean
        NewTopic ordersPlaced() {
            return TopicBuilder
                    .name(TOPIC)
                    .partitions(1)
                    .build();
        }
    }

    @Autowired
    Warehouse warehouse;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @Autowired
    Environment environment;

    @BeforeEach
    void waitForTheListenerAndReset() {
        Listeners.awaitAssignment(listeners, GROUP);
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        warehouse.reset();
    }

    // The test a team would naturally write. It is green.
    @Test
    void whenTheWarehouseIsUpTheStockIsReserved() {
        kafka.send(TOPIC, "order-1");

        await().untilAsserted(() -> assertThat(warehouse.reserved()).containsExactly("order-1"));
    }

    @Test
    void afterTenFailedAttemptsTheRecordIsLoggedAndTheGroupsOffsetMovesPastIt(CapturedOutput output) {
        warehouse.goDown();

        long offset = kafka.send(TOPIC, "order-7");

        await()
                .atMost(Duration.ofSeconds(60))
                .until(() -> Long.valueOf(offset + 1).equals(kafka.committedOffset(GROUP, TOPIC)));
        List<Attempt> attempts = warehouse.attempts();
        assertThat(attempts).hasSize(10);
        assertThat(warehouse.reserved()).isEmpty();
        // Nothing in Spring waits between the attempts: the back-off interval is 0. The test prints how long
        // the ten attempts took, and only asserts a generous upper limit.
        Duration fromFirstToLastAttempt = Duration.ofNanos(attempts.getLast().atNanos() - attempts.getFirst().atNanos());
        System.out.println("### case 30: ten attempts took " + fromFirstToLastAttempt.toMillis() + " ms");
        assertThat(fromFirstToLastAttempt).isLessThan(Duration.ofSeconds(30));
        assertThat(output)
                .containsPattern("ERROR .* o.s.kafka.listener.DefaultErrorHandler +: Backoff "
                        + "FixedBackOffExecution\\[interval=0, currentAttempts=10, maxAttempts=9\\] exhausted for "
                        + "orders.placed-0@" + offset)
                .contains("IllegalStateException: warehouse is down");
    }

    // Kafka still has the record. But the offset is what a consumer group reads from, and it is past the record.
    @Test
    void whenTheWarehouseIsBackNobodyTriesTheSkippedRecordAgain_notEvenAfterTheListenerRestarts()
            throws InterruptedException {
        warehouse.goDown();
        long offset = kafka.send(TOPIC, "order-8");
        await()
                .atMost(Duration.ofSeconds(60))
                .until(() -> Long.valueOf(offset + 1).equals(kafka.committedOffset(GROUP, TOPIC)));

        warehouse.comeBack();
        MessageListenerContainer container = listeners.getListenerContainer(GROUP);
        container.stop();
        container.start();
        Listeners.awaitAssignment(listeners, GROUP);
        kafka.send(TOPIC, "order-9");

        await().untilAsserted(() -> assertThat(warehouse.reserved()).containsExactly("order-9"));
        Thread.sleep(2_000);   // time for a late retry of order-8, if there were one
        assertThat(warehouse.attemptsFor("order-8")).isEqualTo(10);
        assertThat(warehouse.reserved()).containsExactly("order-9");
        assertThat(kafka.valuesIn(TOPIC)).contains("order-8");   // the record itself is still in the topic
    }

    // During the ten attempts the offset is not committed yet. A listener that stops in that window gets the
    // record again when it starts. Case 33 shows a listener for which this does not hold.
    @Test
    void listenerStoppedDuringTheTenAttemptsGetsTheRecordAgainAfterItRestarts() {
        warehouse.goDown();
        long offset = kafka.send(TOPIC, "order-13");

        await().until(() -> warehouse.attemptsFor("order-13") >= 2);   // the retries are running
        MessageListenerContainer container = listeners.getListenerContainer(GROUP);
        container.stop();
        assertThat(warehouse.attemptsFor("order-13")).isLessThan(10);
        assertThat(kafka.committedOffset(GROUP, TOPIC)).isEqualTo(offset);   // not past the record

        warehouse.comeBack();
        container.start();

        await().untilAsserted(() -> assertThat(warehouse.reserved()).containsExactly("order-13"));
    }

    @Test
    void noKafkaPropertyIsSetInThisApplication() {
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment)).isEmpty();
    }
}
