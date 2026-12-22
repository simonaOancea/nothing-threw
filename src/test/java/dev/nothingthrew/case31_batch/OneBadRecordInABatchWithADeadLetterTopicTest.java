package dev.nothingthrew.case31_batch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.MessageListenerContainer;

// The first batch listener again, with the dead-letter topic from case 30.
@KafkaTest
@Import({ImportOrders.class, DeadLetterTopic.class})
class OneBadRecordInABatchWithADeadLetterTopicTest {

    static final String TOPIC = "orders.imported";
    static final String DEAD_LETTERS = "orders.imported-dlt";
    static final String GROUP = "order-import";

    @TestConfiguration
    static class Topics {

        @Bean
        NewTopic ordersImported() {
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
    OrderImport orderImport;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void waitForTheListenerAndReset() {
        Listeners.awaitAssignment(listeners, GROUP);
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        jdbc.update("delete from orders");
        orderImport.reset();
    }

    @Test
    void withADeadLetterTopicTheFourGoodLinesGoToTheDeadLetterTopicTogetherWithTheBadOne() {
        MessageListenerContainer container = listeners.getListenerContainer(GROUP);
        container.stop();
        for (String line : OneBadRecordInABatchTest.FIVE_LINES) {
            kafka.send(TOPIC, line);
        }
        container.start();

        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        assertThat(importedCustomers()).isEmpty();
        assertThat(kafka.valuesIn(DEAD_LETTERS))
                .containsExactly("Ada,100", "Bob,200", "Carl,12o", "Dora,400", "Eve,500");
    }

    private List<String> importedCustomers() {
        return jdbc.queryForList("select customer from orders order by id", String.class);
    }
}
