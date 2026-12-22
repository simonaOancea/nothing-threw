package dev.nothingthrew.case34_newgroup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.util.List;
import java.util.concurrent.TimeUnit;

import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.context.TestPropertySource;

// The setting most people name: spring.kafka.consumer.auto-offset-reset=earliest.
@KafkaTest
@Import(ShipPaidOrders.class)
@TestPropertySource(properties = "spring.kafka.consumer.auto-offset-reset=earliest")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class NewConsumerGroupThatStartsAtTheBeginningTest {

    static final String TOPIC = "orders.paid";
    static final String GROUP = "shipping";

    @TestConfiguration
    static class TopicWithThreeRecordsInIt {

        @Bean
        NewTopic ordersPaid() {
            return TopicBuilder
                    .name(TOPIC)
                    .partitions(1)
                    .build();
        }

        @Bean
        RecordsSentBeforeTheListenerStarts recordsSentBeforeTheListenerStarts(KafkaFromOutside kafka) {
            return new RecordsSentBeforeTheListenerStarts(kafka);
        }
    }

    @Autowired
    Shipments shipments;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @Test
    @Order(1)
    void withEarliestANewGroupReadsWhatWasInTheTopicBeforeItStarted() {
        await().untilAsserted(() -> assertThat(shipments.shipped()).containsExactly("order-1", "order-2", "order-3"));
    }

    // The other side of the same setting: when the offsets are gone, everything still in the topic comes again.
    @Test
    @Order(2)
    void withEarliestAGroupWhoseOffsetsAreGoneGetsEveryRecordInTheTopicAgain() throws Exception {
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        MessageListenerContainer listener = listeners.getListenerContainer(GROUP);
        listener.stop();
        kafka
                .admin()
                .deleteConsumerGroups(List.of(GROUP))
                .all()
                .get(15, TimeUnit.SECONDS);
        shipments.reset();
        kafka.send(TOPIC, "order-4");

        listener.start();

        await().untilAsserted(() -> assertThat(shipments.shipped())
                .containsExactly("order-1", "order-2", "order-3", "order-4"));   // the first three for the second time
    }
}
