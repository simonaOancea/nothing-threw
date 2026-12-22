package dev.nothingthrew.case36_rollback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.util.List;

import dev.nothingthrew.case32_failedsend.insidetransaction.Payments;
import dev.nothingthrew.domain.Order;
import dev.nothingthrew.kafka.KafkaDefaults;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import dev.nothingthrew.kafka.Listeners;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.IsolationLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.test.context.TestPropertySource;

// The fix most people name for the test class next to this one: Kafka transactions.
// One property switches them on for the producer. The two listeners stand in for the consumers of the topic:
// one with default settings, one that reads only committed records.
@KafkaTest
@Import({PrepareParcels.class, PrepareParcelsForCommittedOrders.class})
@TestPropertySource(properties = "spring.kafka.producer.transaction-id-prefix=orders-")
class SendInsideAKafkaTransactionThatRollsBackTest {

    @TestConfiguration
    static class OrdersPlacedTopic {

        @Bean
        NewTopic ordersPlaced() {
            return TopicBuilder
                    .name(OrderService.TOPIC)
                    .partitions(1)
                    .build();
        }
    }

    @Autowired
    OrderService orders;

    @Autowired
    dev.nothingthrew.case32_failedsend.insidetransaction.OrderService ordersWithoutANamedTransactionManager;

    @Autowired
    Payments payments;

    @Autowired
    PrepareParcels consumerWithDefaults;

    @Autowired
    PrepareParcelsForCommittedOrders consumerThatReadsCommitted;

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
        Listeners.awaitAssignment(listeners, "parcels");
        Listeners.awaitAssignment(listeners, "parcels-read-committed");
        payments.reset();
    }

    // Loud, and so it gets fixed: Spring Boot now has two transaction managers, the JPA one and the Kafka one.
    @Test
    void withKafkaTransactionsOnATransactionalMethodThatDoesNotNameItsManagerThrowsOnEveryCall() {
        assertThatThrownBy(() -> ordersWithoutANamedTransactionManager.placeOrder("Ada", 100))
                .isInstanceOf(NoUniqueBeanDefinitionException.class)
                .hasMessageContaining("expected single matching bean but found 2: "
                        + "transactionManager,kafkaTransactionManager");
    }

    @Test
    void whenThePaymentIsDeclinedAfterAWhileAConsumerWithDefaultSettingsReceivesTheOrderThatWasRolledBack()
            throws InterruptedException {
        payments.startDeclining();
        payments.answerAfter(500);   // a remote call. Long enough for the record to reach the broker.

        assertThatThrownBy(() -> orders.placeOrder("Bob", 200))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("payment declined");

        assertThat(ordersOf("Bob")).isZero();   // rolled back in the database
        assertThat(endingWith(",Bob", kafka.valuesIn(OrderService.TOPIC, IsolationLevel.READ_COMMITTED))).isEmpty();
        assertThat(endingWith(",Bob", kafka.valuesIn(OrderService.TOPIC, IsolationLevel.READ_UNCOMMITTED))).hasSize(1);
        await().untilAsserted(() -> assertThat(endingWith(",Bob", consumerWithDefaults.prepared())).hasSize(1));

        // An order that goes through reaches both consumers, so the second one is alive. It never saw Bob.
        payments.reset();
        Order cleos = orders.placeOrder("Cleo", 300);
        await().untilAsserted(() -> assertThat(consumerThatReadsCommitted.prepared()).contains(cleos.getId() + ",Cleo"));
        await().untilAsserted(() -> assertThat(consumerWithDefaults.prepared()).contains(cleos.getId() + ",Cleo"));
        Thread.sleep(1_000);   // time for Bob's record to reach the second consumer, if it did
        assertThat(endingWith(",Bob", consumerThatReadsCommitted.prepared())).isEmpty();
    }

    @Test
    void onlyTheTransactionIdPrefixIsSet_andReadUncommittedIsTheDefaultOfTheClientAndOfSpringBoot() {
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment))
                .containsExactly("spring.kafka.producer.transaction-id-prefix");
        assertThat(ConsumerConfig
                .configDef()
                .defaultValues())
                .containsEntry("isolation.level", "read_uncommitted");
    }

    private int ordersOf(String customer) {
        return jdbc.queryForObject("select count(*) from orders where customer = ?", Integer.class, customer);
    }

    private static List<String> endingWith(String suffix, List<String> values) {
        return values
                .stream()
                .filter(value -> value.endsWith(suffix))
                .toList();
    }
}
