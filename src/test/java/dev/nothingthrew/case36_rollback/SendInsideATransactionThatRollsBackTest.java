package dev.nothingthrew.case36_rollback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.case32_failedsend.insidetransaction.Payments;
import dev.nothingthrew.domain.Order;
import dev.nothingthrew.kafka.KafkaDefaults;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTest;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.TopicBuilder;

// The send sits inside the database transaction, and the transaction rolls back after the send.
// Every Kafka setting is at its default.
@KafkaTest
class SendInsideATransactionThatRollsBackTest {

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
    Payments payments;

    @Autowired
    KafkaFromOutside kafka;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Environment environment;

    @BeforeEach
    void reset() {
        jdbc.update("delete from orders");
        payments.reset();
    }

    @Test
    void whenThePaymentGoesThroughTheOrderIsSavedAndTheMessageGoesOut() {
        Order order = orders.placeOrder("Ada", 100);

        assertThat(customersWithAnOrder()).isEqualTo(1);
        await().untilAsserted(() -> assertThat(kafka.valuesIn(OrderService.TOPIC)).contains(order.getId() + ",Ada"));
    }

    // The caller IS told here: it gets the exception. What it is not told is that the message went out.
    @Test
    void whenThePaymentIsDeclinedTheCallerGetsTheExceptionTheOrderIsRolledBackAndTheMessageIsOutAnyway() {
        payments.startDeclining();

        assertThatThrownBy(() -> orders.placeOrder("Bob", 200))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("payment declined");

        assertThat(customersWithAnOrder()).isZero();
        await().untilAsserted(() -> assertThat(kafka.valuesIn(OrderService.TOPIC)).anyMatch(value -> value.endsWith(",Bob")));
    }

    @Test
    void noKafkaPropertyIsSetInThisApplication() {
        assertThat(KafkaDefaults.springKafkaPropertiesSetIn(environment)).isEmpty();
    }

    private int customersWithAnOrder() {
        return jdbc.queryForObject("select count(*) from orders", Integer.class);
    }
}
