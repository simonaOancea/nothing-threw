package dev.nothingthrew.case31_batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;

import dev.nothingthrew.case31_batch.OrderImport.Call;
import dev.nothingthrew.kafka.KafkaDefaults;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import org.apache.kafka.clients.admin.NewTopic;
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
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.MessageListenerContainer;

// Three batch listeners for the same import, each on a topic of its own. Every Kafka setting is at its default.
// Each test sends five lines as one batch. The third line, "Carl,12o", cannot be imported.
@KafkaTest
@Import({
        ImportOrders.class,
        ImportOrdersAndNameTheBadRecord.class,
        ImportOrdersInOneTransactionAndNameTheBadRecord.class})
@ExtendWith(OutputCaptureExtension.class)
class OneBadRecordInABatchTest {

    static final String[] FIVE_LINES = {"Ada,100", "Bob,200", "Carl,12o", "Dora,400", "Eve,500"};

    static final String TOPIC = "orders.imported";
    static final String GROUP = "order-import";
    static final String TOPIC_BY_INDEX = "orders.imported.by-index";
    static final String GROUP_BY_INDEX = "order-import-by-index";
    static final String TOPIC_ONE_TX = "orders.imported.one-tx";
    static final String GROUP_ONE_TX = "order-import-one-tx";

    @TestConfiguration
    static class Topics {

        @Bean
        NewTopic ordersImported() {
            return onePartition(TOPIC);
        }

        @Bean
        NewTopic ordersImportedByIndex() {
            return onePartition(TOPIC_BY_INDEX);
        }

        @Bean
        NewTopic ordersImportedOneTx() {
            return onePartition(TOPIC_ONE_TX);
        }

        private static NewTopic onePartition(String name) {
            return TopicBuilder
                    .name(name)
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

    @Autowired
    Environment environment;

    @BeforeEach
    void waitForTheListenersAndReset() {
        Listeners.awaitAssignment(listeners, GROUP);
        Listeners.awaitAssignment(listeners, GROUP_BY_INDEX);
        Listeners.awaitAssignment(listeners, GROUP_ONE_TX);
        Listeners.awaitIdle(kafka, GROUP, TOPIC);
        Listeners.awaitIdle(kafka, GROUP_BY_INDEX, TOPIC_BY_INDEX);
        Listeners.awaitIdle(kafka, GROUP_ONE_TX, TOPIC_ONE_TX);
        jdbc.update("delete from orders");
        orderImport.reset();
    }

    // The test a team would naturally write. It is green.
    @Test
    void batchOfGoodLinesIsImported() {
        sendAsOneBatch(GROUP, TOPIC, "Ada,100", "Bob,200", "Dora,400");

        await().untilAsserted(() -> assertThat(importedCustomers()).containsExactly("Ada", "Bob", "Dora"));
        assertThat(orderImport.batchSizes()).containsExactly(3);
    }

    @Test
    void oneBadLineMakesTheListenerDiscardTheWholeBatchAfterTenAttempts(CapturedOutput output)
            throws InterruptedException {
        sendAsOneBatch(GROUP, TOPIC, FIVE_LINES);

        Listeners.awaitIdle(kafka, GROUP, TOPIC);   // the group's offset is past all five records
        List<Call> calls = orderImport.calls();
        assertThat(orderImport.batchSizes()).containsExactly(5, 5, 5, 5, 5, 5, 5, 5, 5, 5);
        assertThat(importedCustomers()).isEmpty();   // the four good lines are gone with the bad one
        assertThat(output)
                .containsPattern("ERROR .* o.s.k.l.FallbackBatchErrorHandler +: Records discarded: "
                        + "orders.imported-0@\\d+,orders.imported-0@\\d+,orders.imported-0@\\d+,"
                        + "orders.imported-0@\\d+,orders.imported-0@\\d+");
        Duration fromFirstToLastAttempt = Duration.ofNanos(calls.getLast().atNanos() - calls.getFirst().atNanos());
        System.out.println("### case 31: ten attempts for the batch took " + fromFirstToLastAttempt.toMillis() + " ms");
        assertThat(fromFirstToLastAttempt).isLessThan(Duration.ofSeconds(30));

        kafka.send(TOPIC, "Finn,600");   // the listener carries on with the next record
        await().untilAsserted(() -> assertThat(importedCustomers()).containsExactly("Finn"));
        Thread.sleep(2_000);   // time for a late retry of the batch, if there were one
        assertThat(importedCustomers()).containsExactly("Finn");
    }

    // The documented way, with one transaction per line: only the bad line is given up.
    @Test
    void namingTheBadRecordWithOneTransactionPerLineLosesOnlyTheBadLine() {
        sendAsOneBatch(GROUP_BY_INDEX, TOPIC_BY_INDEX, FIVE_LINES);

        Listeners.awaitIdle(kafka, GROUP_BY_INDEX, TOPIC_BY_INDEX);
        assertThat(importedCustomers()).containsExactly("Ada", "Bob", "Dora", "Eve");
        assertThat(orderImport.batchSizes()).hasSize(14);   // Ada, Bob, ten times Carl, Dora, Eve
    }

    // The documented way, kept inside one transaction for the batch. The container commits the offsets of the
    // records before the named one, and the transaction that held their rows has rolled back.
    @Test
    void namingTheBadRecordInsideOneTransactionLosesTheGoodLinesBeforeIt() throws InterruptedException {
        sendAsOneBatch(GROUP_ONE_TX, TOPIC_ONE_TX, FIVE_LINES);

        Listeners.awaitIdle(kafka, GROUP_ONE_TX, TOPIC_ONE_TX);
        Thread.sleep(2_000);   // time for Ada and Bob to be delivered again, if they were
        assertThat(importedCustomers()).containsExactly("Dora", "Eve");
        // All five once, then nine more times from Carl on, then Dora and Eve alone. Ada and Bob never come back.
        assertThat(orderImport.batchSizes()).containsExactly(5, 3, 3, 3, 3, 3, 3, 3, 3, 3, 2);
    }

    @Test
    void noKafkaPropertyIsSetInThisApplication() {
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment)).isEmpty();
    }

    // Stops the listener, sends, and starts it again, so that its first poll returns all the records together.
    private void sendAsOneBatch(String listenerId, String topic, String... lines) {
        MessageListenerContainer container = listeners.getListenerContainer(listenerId);
        container.stop();
        for (String line : lines) {
            kafka.send(topic, line);
        }
        container.start();
    }

    private List<String> importedCustomers() {
        return jdbc.queryForList("select customer from orders order by id", String.class);
    }
}
