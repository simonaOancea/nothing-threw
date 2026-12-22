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
import org.springframework.test.context.TestPropertySource;

// Lead 6 with the fix the error message asks for: an ErrorHandlingDeserializer around the JSON deserializer.
// The loop is gone. The record that is not JSON is now given up at the first attempt, with one ERROR line,
// which is what case 30 shows after ten attempts.
@KafkaTest
@Import(InvoiceOrders.class)
@TestPropertySource(properties = {
        "spring.kafka.consumer.value-deserializer=org.springframework.kafka.support.serializer.ErrorHandlingDeserializer",
        "spring.kafka.consumer.properties.spring.deserializer.value.delegate.class="
                + "org.springframework.kafka.support.serializer.JacksonJsonDeserializer",
        "spring.kafka.consumer.properties.spring.json.value.default.type="
                + "dev.nothingthrew.leads_dropped.kafka.Invoices$OrderPlaced"})
@ExtendWith(OutputCaptureExtension.class)
class RecordThatCannotBeDeserializedWithAnErrorHandlingDeserializerTest {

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
    void withAnErrorHandlingDeserializerTheRecordIsGivenUpAtOnceWithOneLogLineAndTheListenerMovesOn(
            CapturedOutput output) {
        Listeners.awaitAssignment(listeners, GROUP);

        kafka.send(TOPIC, "{\"orderId\":1,\"customer\":\"Ada\"}");
        long badRecord = kafka.send(TOPIC, "this is not JSON");
        kafka.send(TOPIC, "{\"orderId\":3,\"customer\":\"Cleo\"}");

        await().untilAsserted(() -> assertThat(invoices.invoiced())
                .containsExactly(new OrderPlaced(1, "Ada"), new OrderPlaced(3, "Cleo")));
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        assertThat(output)
                .containsPattern("ERROR .* o.s.kafka.listener.DefaultErrorHandler +: Backoff "
                        + "FixedBackOffExecution\\[interval=0, currentAttempts=1, maxAttempts=0\\] exhausted for "
                        + "orders.placed.json-0@" + badRecord);
        assertThat(errorLinesIn(output)).isEqualTo(1);
    }

    private static long errorLinesIn(CapturedOutput output) {
        return output
                .getAll()
                .lines()
                .filter(line -> line.contains(" ERROR "))
                .count();
    }
}
