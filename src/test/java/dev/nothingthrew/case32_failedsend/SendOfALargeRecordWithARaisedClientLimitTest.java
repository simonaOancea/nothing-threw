package dev.nothingthrew.case32_failedsend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.context.TestPropertySource;

// With defaults, a record of 2 MB throws from send(), and the message names the setting: max.request.size
// (FailedSendTest.recordLargerThanTheClientsOwnLimitThrowsFromSend). Here that setting is raised to 5 MB,
// and nothing else is changed. The topic and the broker keep their own default limit of about 1 MB.
@KafkaTest
@TestPropertySource(properties = "spring.kafka.producer.properties.max.request.size=5242880")
@ExtendWith(OutputCaptureExtension.class)
class SendOfALargeRecordWithARaisedClientLimitTest {

    @TestConfiguration
    static class OrdersPlacedTopic {

        @Bean
        NewTopic ordersPlaced() {
            return TopicBuilder
                    .name(Topics.ORDERS_PLACED)
                    .partitions(1)
                    .build();
        }
    }

    @Autowired
    KafkaTemplate<Object, Object> template;

    @Autowired
    KafkaFromOutside kafka;

    @Test
    void afterRaisingTheClientLimitSendNoLongerThrowsAndTheBrokersRefusalIsOnlyInTheFutureAndTheLog(
            CapturedOutput output) {
        String twoMegabytes = "x".repeat(2 * 1024 * 1024);

        CompletableFuture<SendResult<Object, Object>> sending = template.send(Topics.ORDERS_PLACED, twoMegabytes);

        assertThatThrownBy(sending::get)   // only a caller who asks finds out
                .isInstanceOf(ExecutionException.class)
                .hasRootCauseInstanceOf(RecordTooLargeException.class);
        await().untilAsserted(() -> assertThat(output)
                .containsPattern("ERROR .* o.s.k.support.LoggingProducerListener +: Exception thrown when sending "
                        + "a message with key='null' and payload='xxxx")
                .contains("RecordTooLargeException"));
        assertThat(kafka.valuesIn(Topics.ORDERS_PLACED)).isEmpty();
    }
}
