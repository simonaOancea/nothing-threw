package dev.nothingthrew.case35_stoppedlistener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import dev.nothingthrew.kafka.KafkaDefaults;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.event.ConsumerStoppedEvent;
import org.springframework.kafka.event.KafkaEvent;
import org.springframework.kafka.listener.MessageListenerContainer;

// One record makes the listener throw a StackOverflowError. Every Kafka setting is at its default.
// The tests run in order, because each one continues from the state the one before left behind.
@KafkaTest
@Import(ImportCategories.class)
@ExtendWith(OutputCaptureExtension.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ListenerStoppedByAnErrorTest {

    static final String TOPIC = "categories.changed";
    static final String GROUP = "category-import";
    static final String VERY_DEEP = "(".repeat(500_000);   // half a megabyte of opening brackets

    static class KafkaEvents {

        final List<KafkaEvent> seen = new CopyOnWriteArrayList<>();

        @EventListener
        void on(KafkaEvent event) {
            seen.add(event);
        }
    }

    @TestConfiguration
    static class Config {

        @Bean
        NewTopic categoriesChanged() {
            return TopicBuilder
                    .name(TOPIC)
                    .partitions(1)
                    .build();
        }

        @Bean
        KafkaEvents kafkaEvents() {
            return new KafkaEvents();
        }
    }

    @Autowired
    CategoryTree tree;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @Autowired
    KafkaEvents events;

    @Autowired
    ConfigurableApplicationContext application;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Environment environment;

    // The test a team would naturally write. It is green.
    @Test
    @Order(1)
    void ordinaryRecordIsImported() {
        Listeners.awaitAssignment(listeners, GROUP);

        kafka.send(TOPIC, "(books(fiction))");

        await().untilAsserted(() -> assertThat(tree.depths()).containsExactly(2));
    }

    @Test
    @Order(2)
    void errorInTheListenerStopsItsContainerWhileTheApplicationStaysUp(CapturedOutput output)
            throws InterruptedException {
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        tree.reset();
        MessageListenerContainer listener = listeners.getListenerContainer(GROUP);

        long offset = kafka.send(TOPIC, VERY_DEEP);

        await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> !listener.isRunning());
        assertThat(output)
                .containsPattern("ERROR .* o.s.k.l.KafkaMessageListenerContainer +: Stopping container due to an Error")
                .contains("java.lang.StackOverflowError");
        assertThat(tree.calls()).isEqualTo(1);                   // one attempt. The error handler of case 30
        assertThat(output).doesNotContain("DefaultErrorHandler");   // is never asked.

        // The application itself is up, and its other parts work.
        assertThat(application.isRunning()).isTrue();
        assertThat(jdbc.queryForObject("select 1", Integer.class)).isEqualTo(1);

        // Nothing is read from the topic any more.
        kafka.send(TOPIC, "(music)");
        Thread.sleep(2_000);   // time for the next record to be imported, if it were
        assertThat(tree.depths()).isEmpty();
        assertThat(kafka.committedOffset(GROUP, TOPIC)).isEqualTo(offset);   // the deep record is still the next one

        // What says so outside the log: the container's own state, and an event nobody listens to by default.
        assertThat(events.seen)
                .filteredOn(ConsumerStoppedEvent.class::isInstance)
                .extracting(event -> ((ConsumerStoppedEvent) event).getReason())
                .containsExactly(ConsumerStoppedEvent.Reason.ERROR);
    }

    // Starting the listener again, as a restart of the application would, ends at the same record.
    @Test
    @Order(3)
    void startingTheListenerAgainStopsItAgainAtTheSameRecord(CapturedOutput output) {
        MessageListenerContainer listener = listeners.getListenerContainer(GROUP);
        assertThat(listener.isRunning()).isFalse();
        tree.reset();

        listener.start();

        await()
                .atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(output).contains("Stopping container due to an Error"));
        await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> !listener.isRunning());
        assertThat(tree.calls()).isEqualTo(1);
        assertThat(tree.depths()).isEmpty();   // "(music)" is still waiting behind the deep record
    }

    @Test
    @Order(4)
    void noKafkaPropertyIsSetInThisApplication() {
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment)).isEmpty();
    }
}
