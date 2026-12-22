package dev.nothingthrew.case32_failedsend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case32_failedsend.insidetransaction.Payments;
import dev.nothingthrew.domain.Order;
import org.apache.kafka.common.errors.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

// No broker at all: the address points at a port where nothing listens. This test starts no Kafka container.
//
// NOT TESTED AT THE DEFAULT. Without a broker send() waits for max.block.ms, which is 60 seconds by default.
// This test shortens it to 2 seconds.
@PlainSpringTest
@DirtiesContext
@Import(dev.nothingthrew.case32_failedsend.aftercommit.AnnounceOrderPlaced.class)
@TestPropertySource(properties = "spring.kafka.producer.properties.max.block.ms=2000")
@ExtendWith(OutputCaptureExtension.class)
class SendWithoutABrokerTest {

    @DynamicPropertySource
    static void brokerAddressWhereNothingListens(DynamicPropertyRegistry registry) throws IOException {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        registry.add("spring.kafka.bootstrap-servers", () -> "localhost:" + freePort);
    }

    @Autowired
    dev.nothingthrew.case32_failedsend.aftercommit.OrderService sendingAfterCommit;

    @Autowired
    dev.nothingthrew.case32_failedsend.insidetransaction.OrderService sendingInsideTheTransaction;

    @Autowired
    Payments payments;

    @Autowired
    KafkaTemplate<Object, Object> template;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("delete from orders");
        payments.reset();
    }

    @Test
    void withoutABrokerSendBlocksForMaxBlockMsAndThenThrows() {
        long start = System.nanoTime();

        assertThatThrownBy(() -> template.send(Topics.ORDERS_PLACED, "7,Ada"))
                .isInstanceOf(KafkaException.class)
                .hasMessage("Send failed")
                .hasRootCauseInstanceOf(TimeoutException.class)
                .rootCause()
                .hasMessageContaining("Topic orders.placed not present in metadata after 2000 ms");

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void fromAnAfterCommitListenerThatExceptionIsOnlyLoggedAndTheOrderStaysCommitted(CapturedOutput output) {
        long start = System.nanoTime();

        Order order = sendingAfterCommit.placeOrder("Ada", 100);   // nothing throws

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofSeconds(2));
        assertThat(order.getId()).isNotNull();
        assertThat(orderRows()).isEqualTo(1);
        assertThat(output)
                .containsPattern("ERROR .* TransactionSynchronization.afterCompletion threw exception")
                .contains("KafkaException: Send failed");
    }

    // The same send inside the transaction is the loud one here: the caller gets the exception, and the order
    // is rolled back.
    @Test
    void fromInsideTheTransactionTheSameExceptionReachesTheCallerAndRollsTheOrderBack() {
        assertThatThrownBy(() -> sendingInsideTheTransaction.placeOrder("Ada", 100))
                .isInstanceOf(KafkaException.class)
                .hasMessage("Send failed");

        assertThat(orderRows()).isZero();
    }

    private int orderRows() {
        return jdbc.queryForObject("select count(*) from orders", Integer.class);
    }
}
