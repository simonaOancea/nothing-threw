package dev.nothingthrew.case34_newgroup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.util.List;
import java.util.concurrent.TimeUnit;

import dev.nothingthrew.kafka.KafkaDefaults;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.MessageListenerContainer;

// A listener whose consumer group has no stored offsets: because it is new, or because its offsets are gone.
// Every Kafka setting is at its default. Three records are in the topic before the listener first starts.
// The tests run in order, because each one continues from the state the one before left behind.
@KafkaTest
@Import(ShipPaidOrders.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class NewConsumerGroupTest {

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

    @Autowired
    Environment environment;

    @Test
    @Order(1)
    void recordsThatWereInTheTopicBeforeTheGroupFirstStartedAreNeverRead() throws InterruptedException {
        Listeners.awaitAssignment(listeners, GROUP);
        assertThat(kafka.valuesIn(TOPIC)).containsExactly("order-1", "order-2", "order-3");

        kafka.send(TOPIC, "order-4");

        await().untilAsserted(() -> assertThat(shipments.shipped()).containsExactly("order-4"));
        Thread.sleep(2_000);   // time for the three older records to arrive, if they did
        assertThat(shipments.shipped()).containsExactly("order-4");
        assertThat(kafka.committedOffset(GROUP, TOPIC)).isEqualTo(4);
    }

    @Test
    @Order(2)
    void groupWithStoredOffsetsCarriesOnWhereItStopped() {
        MessageListenerContainer listener = listeners.getListenerContainer(GROUP);
        listener.stop();
        kafka.send(TOPIC, "order-5");
        kafka.send(TOPIC, "order-6");

        listener.start();

        await().untilAsserted(() -> assertThat(shipments.shipped()).contains("order-5", "order-6"));
    }

    // The real thing takes a week: the broker drops the offsets of a group that has had no member for
    // offsets.retention.minutes (7 days by default). That is not tested. The test deletes the group instead.
    @Test
    @Order(3)
    void whenTheGroupsStoredOffsetsAreGoneTheListenerStartsAtTheEndAgainAndSkipsWhatArrivedMeanwhile()
            throws Exception {
        MessageListenerContainer listener = listeners.getListenerContainer(GROUP);
        listener.stop();
        kafka
                .admin()
                .deleteConsumerGroups(List.of(GROUP))
                .all()
                .get(15, TimeUnit.SECONDS);
        assertThat(kafka.committedOffset(GROUP, TOPIC)).isNull();
        kafka.send(TOPIC, "order-7");
        kafka.send(TOPIC, "order-8");

        listener.start();
        Listeners.awaitAssignment(listeners, GROUP);
        kafka.send(TOPIC, "order-9");

        await().untilAsserted(() -> assertThat(shipments.shipped()).contains("order-9"));
        Thread.sleep(2_000);   // time for order-7 and order-8 to arrive, if they did
        assertThat(shipments.shipped()).doesNotContain("order-7", "order-8");
    }

    @Test
    @Order(4)
    void noKafkaPropertyIsSetInThisApplication_andTheClientsDefaultIsToStartAtTheEnd() {
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment)).isEmpty();
        assertThat(ConsumerConfig
                .configDef()
                .defaultValues())
                .containsEntry("auto.offset.reset", "latest");
    }
}
