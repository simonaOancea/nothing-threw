package dev.nothingthrew.case30_failingrecord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import dev.nothingthrew.case30_failingrecord.deadletter.DeadLetterTopic;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;

// The same listener, with the fix most people name: a dead-letter topic.
@KafkaTest
@Import({ReserveStock.class, DeadLetterTopic.class})
class RecordThatKeepsFailingWithADeadLetterTopicTest {

    static final String TOPIC = "orders.placed";
    static final String DEAD_LETTERS = "orders.placed-dlt";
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

        @Bean
        NewTopic deadLetters() {
            return TopicBuilder
                    .name(DEAD_LETTERS)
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

    @BeforeEach
    void waitForTheListenerAndReset() {
        Listeners.awaitAssignment(listeners, GROUP);
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        warehouse.reset();
    }

    @Test
    void withADeadLetterTopicTheRecordIsStillGivenUpAfterTenAttemptsButItIsKeptInTheDeadLetterTopic() {
        warehouse.goDown();

        long offset = kafka.send(TOPIC, "order-7");

        await()
                .atMost(Duration.ofSeconds(60))
                .until(() -> Long.valueOf(offset + 1).equals(kafka.committedOffset(GROUP, TOPIC)));
        assertThat(warehouse.attemptsFor("order-7")).isEqualTo(10);
        assertThat(warehouse.reserved()).isEmpty();
        assertThat(kafka.valuesIn(DEAD_LETTERS)).containsExactly("order-7");
    }
}
