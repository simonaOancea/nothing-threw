package dev.nothingthrew.leads_dropped.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.kafka.KafkaDefaults;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import org.apache.kafka.clients.admin.NewTopic;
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

// Lead 7, checked and dropped: it reproduces, but the listener never works at all, so a team finds it at once.
// The topic is "orders.paid". The listener says "orders.piad". The broker is the image as it comes, where
// auto.create.topics.enable is on. Every Kafka setting of the application is at its default.
@KafkaTest
@Import(BillOrders.class)
@ExtendWith(OutputCaptureExtension.class)
class ListenerForAMisspelledTopicTest {

    @TestConfiguration
    static class OrdersPaidTopic {

        @Bean
        NewTopic ordersPaid() {
            return TopicBuilder
                    .name("orders.paid")
                    .partitions(1)
                    .build();
        }
    }

    @Autowired
    BillOrders billing;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @Autowired
    Environment environment;

    // The capture holds the log of the application's start as well, because this is the first test of its class.
    @Test
    void applicationStartsTheBrokerCreatesTheMisspelledTopicAndTheListenerWaitsThereForever(CapturedOutput output)
            throws InterruptedException {
        Listeners.awaitAssignment(listeners, "billing");   // it did get a partition: of the topic it asked for
        assertThat(kafka.topics()).contains("orders.paid", "orders.piad");

        kafka.send("orders.paid", "order-1");

        Thread.sleep(2_000);   // time for the record to arrive, if it did
        assertThat(billing.billed()).isEmpty();
        assertThat(listeners
                .getListenerContainer("billing")
                .isRunning()).isTrue();
        assertThat(output).doesNotContain(" ERROR ");
        // What does say so: the Kafka client warns while the broker is still creating the topic. Once, in the
        // runs here. The test prints the number and asserts only that there is at least one such line.
        long warnings = output
                .getAll()
                .lines()
                .filter(line -> line.contains(" WARN ") && line.contains("orders.piad=UNKNOWN_TOPIC_OR_PARTITION"))
                .count();
        System.out.println("### lead 7, broker creates topics: warnings about the topic at startup: " + warnings);
        assertThat(warnings).isGreaterThanOrEqualTo(1);
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment)).isEmpty();
    }
}
