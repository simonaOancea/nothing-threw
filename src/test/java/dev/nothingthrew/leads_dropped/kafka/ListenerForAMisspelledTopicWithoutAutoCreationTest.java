package dev.nothingthrew.leads_dropped.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTestcontainersConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.kafka.KafkaContainer;

// Lead 7 on a broker that does not create topics by itself, as many production clusters are set up.
// The broker of this class is its own, because the setting belongs to the broker:
// auto.create.topics.enable=false. Its address reaches the application as spring.kafka.bootstrap-servers.
@PlainSpringTest
@DirtiesContext
@Import(BillOrders.class)
@ExtendWith(OutputCaptureExtension.class)
class ListenerForAMisspelledTopicWithoutAutoCreationTest {

    static final KafkaContainer BROKER = new KafkaContainer(KafkaTestcontainersConfiguration.KAFKA)
            .withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "false");

    static KafkaFromOutside kafka;

    @DynamicPropertySource
    static void startTheBroker(DynamicPropertyRegistry registry) {
        BROKER.start();
        kafka = new KafkaFromOutside(BROKER.getBootstrapServers());
        registry.add("spring.kafka.bootstrap-servers", BROKER::getBootstrapServers);
    }

    @AfterAll
    static void stopTheBroker() {
        kafka.close();
        BROKER.stop();
    }

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @Test
    void applicationStartsAndTheListenerRunsWithoutATopic_theOnlyTraceIsAWarningThatRepeats(CapturedOutput output)
            throws InterruptedException {
        MessageListenerContainer listener = listeners.getListenerContainer("billing");
        assertThat(listener.isRunning()).isTrue();   // the application started, and so did the listener
        assertThat(kafka.topics()).doesNotContain("orders.piad");

        await().until(() -> warningsAboutTheTopicIn(output) >= 3);

        Thread.sleep(2_000);   // time for the listener to stop or to fail, if it did
        assertThat(listener.isRunning()).isTrue();
        assertThat(listener.getAssignedPartitions()).isEmpty();
        assertThat(output).doesNotContain(" ERROR ");
        assertThat(output)
                .containsPattern("WARN .* org.apache.kafka.clients.NetworkClient +: \\[Consumer clientId=consumer-billing-\\d+, "
                        + "groupId=billing\\] The metadata response from the cluster reported a recoverable issue with "
                        + "correlation id \\d+ : \\{orders.piad=UNKNOWN_TOPIC_OR_PARTITION\\}");
        System.out.println("### lead 7: warnings about the missing topic so far: " + warningsAboutTheTopicIn(output));
    }

    private static long warningsAboutTheTopicIn(CapturedOutput output) {
        return output
                .getAll()
                .lines()
                .filter(line -> line.contains(" WARN ") && line.contains("orders.piad=UNKNOWN_TOPIC_OR_PARTITION"))
                .count();
    }
}
