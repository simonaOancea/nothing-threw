package dev.nothingthrew.case32_failedsend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.kafka.KafkaDefaults;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.apache.kafka.common.errors.SerializationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaProducerException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

// An order is saved, and a listener sends a message about it after the commit. Every Kafka setting of the
// application is at its default.
//
// The test needs a send that fails after send() has returned. It gets one by giving the topic a size limit of
// 300 bytes, so the broker refuses a record with a long customer name. That limit is a setting of the topic,
// not of the application.
@KafkaTest
@Import({
        dev.nothingthrew.case32_failedsend.aftercommit.AnnounceOrderPlaced.class,
        dev.nothingthrew.case32_failedsend.waiting.AnnounceOrderPlaced.class,
        dev.nothingthrew.case32_failedsend.beforecommit.AnnounceOrderPlaced.class})
@ExtendWith(OutputCaptureExtension.class)
class FailedSendTest {

    static final String LONG_NAME = "Ada ".repeat(60);   // 240 characters: fits the database column, not the topic

    @TestConfiguration
    static class TopicWithASizeLimit {

        @Bean
        NewTopic ordersPlaced() {
            return TopicBuilder
                    .name(Topics.ORDERS_PLACED)
                    .partitions(1)
                    .config("max.message.bytes", "300")
                    .build();
        }
    }

    @Autowired
    dev.nothingthrew.case32_failedsend.aftercommit.OrderService sendingAfterCommit;

    @Autowired
    dev.nothingthrew.case32_failedsend.waiting.OrderService sendingAfterCommitAndWaiting;

    @Autowired
    dev.nothingthrew.case32_failedsend.beforecommit.OrderService sendingBeforeCommitAndWaiting;

    @Autowired
    KafkaTemplate<Object, Object> template;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Environment environment;

    @BeforeEach
    void reset() {
        jdbc.update("delete from orders");
    }

    // The test a team would naturally write. It is green.
    @Test
    void whenTheBrokerAcceptsTheRecordTheMessageGoesOut() {
        Order order = sendingAfterCommit.placeOrder("Ada", 100);

        await().untilAsserted(() -> assertThat(kafka.valuesIn(Topics.ORDERS_PLACED)).contains(order.getId() + ",Ada"));
    }

    @Test
    void whenTheBrokerRefusesTheRecordTheCallerSeesNothingAndTheFailureIsOnlyLogged(CapturedOutput output)
            throws InterruptedException {
        Order order = sendingAfterCommit.placeOrder(LONG_NAME, 100);   // nothing throws

        assertThat(order.getId()).isNotNull();
        assertThat(orderRows()).isEqualTo(1);   // the order is committed
        await().untilAsserted(() -> assertThat(output)
                .containsPattern("ERROR .* o.s.k.support.LoggingProducerListener +: Exception thrown when sending "
                        + "a message with key='null' and payload='" + order.getId() + ",Ada Ada .*' to topic orders.placed")
                .contains("RecordTooLargeException"));
        Thread.sleep(1_000);   // time for the record to arrive after all, if it did
        assertThat(messagesAbout(order)).isEmpty();   // the message never went out
    }

    @Test
    void futureCarriesTheFailureForACallerWhoAsks() {
        CompletableFuture<SendResult<Object, Object>> sending = template.send(Topics.ORDERS_PLACED, "7," + LONG_NAME);

        assertThatThrownBy(sending::get)
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(KafkaProducerException.class)
                .hasRootCauseInstanceOf(RecordTooLargeException.class);
    }

    // The fix most people name: wait for the future. After the commit that only moves the failure to another log line.
    @Test
    void waitingForTheFutureInAnAfterCommitListenerStillTellsTheCallerNothing(CapturedOutput output) {
        Order order = sendingAfterCommitAndWaiting.placeOrder(LONG_NAME, 100);   // nothing throws

        assertThat(order.getId()).isNotNull();
        assertThat(orderRows()).isEqualTo(1);
        assertThat(messagesAbout(order)).isEmpty();
        assertThat(output)
                .containsPattern("ERROR .* TransactionSynchronization.afterCompletion threw exception")
                .contains("RecordTooLargeException");
    }

    @Test
    void waitingForTheFutureBeforeTheCommitReachesTheCallerAndRollsTheOrderBack() {
        assertThatThrownBy(() -> sendingBeforeCommitAndWaiting.placeOrder(LONG_NAME, 100))
                .isInstanceOf(CompletionException.class)
                .hasRootCauseInstanceOf(RecordTooLargeException.class);

        assertThat(orderRows()).isZero();
    }

    // Two failures that do reach the caller of send(), because the client finds them before it sends anything.
    @Test
    void recordLargerThanTheClientsOwnLimitThrowsFromSend() {
        String twoMegabytes = "x".repeat(2 * 1024 * 1024);

        assertThatThrownBy(() -> template.send(Topics.ORDERS_PLACED, twoMegabytes))
                .isInstanceOf(KafkaException.class)
                .hasMessage("Send failed")
                .hasRootCauseInstanceOf(RecordTooLargeException.class)
                .rootCause()
                .hasMessageContaining("larger than 1048576, which is the value of the max.request.size configuration");
    }

    @Test
    void valueThatTheSerializerCannotHandleThrowsFromSend() {
        assertThatThrownBy(() -> template.send(Topics.ORDERS_PLACED, new java.util.Date()))
                .isInstanceOf(SerializationException.class)
                .hasMessageContaining("Can't convert value of class java.util.Date");
    }

    // With the broker's default (auto.create.topics.enable is on in this image), a wrong topic name is no failure.
    @Test
    void sendToATopicThatDoesNotExistSucceedsBecauseTheBrokerCreatesTheTopic() throws Exception {
        assertThat(kafka.topics()).doesNotContain("orders.plaecd");

        template
                .send("orders.plaecd", "7,Ada")
                .get();   // nothing throws

        assertThat(kafka.topics()).contains("orders.plaecd");
        assertThat(kafka.valuesIn("orders.plaecd")).containsExactly("7,Ada");
    }

    @Test
    void noKafkaPropertyIsSetInThisApplication_andAcksAllIsAlreadyTheClientsDefault() {
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment)).isEmpty();
        assertThat(template
                .getProducerFactory()
                .getConfigurationProperties())
                .containsOnlyKeys("bootstrap.servers", "security.protocol", "key.serializer", "value.serializer");
        assertThat(ProducerConfig
                .configDef()
                .defaultValues())
                .containsEntry("acks", "all")
                .containsEntry("retries", Integer.MAX_VALUE)
                .containsEntry("delivery.timeout.ms", 120_000)
                .containsEntry("max.block.ms", 60_000L);
    }

    private List<String> messagesAbout(Order order) {
        return kafka
                .valuesIn(Topics.ORDERS_PLACED)
                .stream()
                .filter(value -> value.startsWith(order.getId() + ","))
                .toList();
    }

    private int orderRows() {
        return jdbc.queryForObject("select count(*) from orders", Integer.class);
    }
}
