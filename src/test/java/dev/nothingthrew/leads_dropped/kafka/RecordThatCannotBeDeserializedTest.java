package dev.nothingthrew.leads_dropped.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import dev.nothingthrew.leads_dropped.kafka.Invoices.OrderPlaced;
import org.apache.kafka.clients.admin.NewTopic;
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
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.context.TestPropertySource;

// Lead 6, checked and dropped: it is the opposite of quiet. A JSON listener, configured as the Spring Boot
// reference shows, meets a record that is not JSON. It neither stops nor skips the record. It fails on the
// same record again and again, without a pause, and writes two ERROR lines each time.
//
// The test stops the listener as soon as it has seen the loop, because the log grows by tens of thousands of
// lines per second (71,139 ERROR lines in 3 seconds in one run on 22 December 2026).
@KafkaTest
@Import(InvoiceOrders.class)
@TestPropertySource(properties = {
        "spring.kafka.consumer.value-deserializer=org.springframework.kafka.support.serializer.JacksonJsonDeserializer",
        "spring.kafka.consumer.properties.spring.json.value.default.type="
                + "dev.nothingthrew.leads_dropped.kafka.Invoices$OrderPlaced"})
@ExtendWith(OutputCaptureExtension.class)
class RecordThatCannotBeDeserializedTest {

    static final String TOPIC = "orders.placed.json";
    static final String GROUP = "invoicing";

    @TestConfiguration
    static class OrdersPlacedJsonTopic {

        @Bean
        NewTopic ordersPlacedJson() {
            return TopicBuilder
                    .name(TOPIC)
                    .partitions(1)
                    .build();
        }
    }

    @Autowired
    Invoices invoices;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @Test
    void withoutAnErrorHandlingDeserializerTheListenerFailsOnTheSameRecordAgainAndAgainAndReadsNothingBehindIt(
            CapturedOutput output) {
        Listeners.awaitAssignment(listeners, GROUP);
        kafka.send(TOPIC, "{\"orderId\":1,\"customer\":\"Ada\"}");
        await().untilAsserted(() -> assertThat(invoices.invoiced()).containsExactly(new OrderPlaced(1, "Ada")));
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        MessageListenerContainer listener = listeners.getListenerContainer(GROUP);

        long badRecord = kafka.send(TOPIC, "this is not JSON");
        kafka.send(TOPIC, "{\"orderId\":3,\"customer\":\"Cleo\"}");

        await().until(() -> consumerExceptionsIn(output) >= 20);   // twenty rounds on the same record
        boolean stillRunning = listener.isRunning();
        listener.stop();

        assertThat(stillRunning).isTrue();                                        // it did not stop by itself
        assertThat(invoices.invoiced()).containsExactly(new OrderPlaced(1, "Ada"));   // Cleo's order was never read
        assertThat(kafka.committedOffset(GROUP, TOPIC)).isEqualTo(badRecord);      // and it did not skip the record
        assertThat(output)
                .containsPattern("ERROR .* o.s.k.l.KafkaMessageListenerContainer +: Consumer exception")
                .contains("This error handler cannot process 'SerializationException's directly; please consider "
                        + "configuring an 'ErrorHandlingDeserializer' in the value and/or key deserializer")
                .contains("RecordDeserializationException: Error deserializing VALUE for partition "
                        + "orders.placed.json-0 at offset " + badRecord);
    }

    private static long consumerExceptionsIn(CapturedOutput output) {
        return output
                .getAll()
                .lines()
                .filter(line -> line.contains("ERROR") && line.contains("Consumer exception"))
                .count();
    }
}
