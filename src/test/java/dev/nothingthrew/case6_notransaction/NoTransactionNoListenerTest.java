package dev.nothingthrew.case6_notransaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Order;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;

@PlainSpringTest
@ExtendWith(OutputCaptureExtension.class)
class NoTransactionNoListenerTest {

    // The class inside Spring that decides whether a @TransactionalEventListener method gets called.
    static final Logger SPRING_LISTENER_LOGGER = (Logger) LoggerFactory
            .getLogger("org.springframework.transaction.event.TransactionalApplicationListenerMethodAdapter");

    @Autowired
    OrderImporter importer;

    @Autowired
    dev.nothingthrew.case6_notransaction.loud.OrderImporter importerWithStrictListener;

    @Autowired
    Mailbox mailbox;

    @Autowired
    JdbcTemplate jdbc;

    ListAppender<ILoggingEvent> springListenerLog = new ListAppender<>();

    @BeforeEach
    void reset() {
        mailbox.clear();
        jdbc.update("delete from orders");
        springListenerLog.start();
        SPRING_LISTENER_LOGGER.addAppender(springListenerLog);
    }

    @AfterEach
    void restoreLogging() {
        SPRING_LISTENER_LOGGER.detachAppender(springListenerLog);
        SPRING_LISTENER_LOGGER.setLevel(null);
    }

    @Test
    void eventPublishedWithoutATransactionNeverReachesTheListener() {
        Order order = importer.importOrder("Ada", 100);   // nothing throws

        assertThat(orderRows()).isEqualTo(1);
        assertThat(mailbox.sent()).doesNotContain("confirmation for order " + order.getId());
    }

    @Test
    void sameEventPublishedInsideATransactionReachesTheListener() {
        Order order = importer.importOrderInTransaction("Ada", 100);

        assertThat(mailbox.sent()).containsExactlyInAnyOrder(
                "confirmation for order " + order.getId(),
                "warehouse note for order " + order.getId());
    }

    @Test
    void fallbackExecutionRunsTheListenerWithoutATransaction() {
        Order order = importer.importOrder("Ada", 100);

        assertThat(mailbox.sent()).containsExactly("warehouse note for order " + order.getId());
    }

    // --- What is logged ---

    @Test
    void atTheDefaultLogLevelTheDiscardLeavesNoTraceInTheLog(CapturedOutput output) {
        importer.importOrder("Ada", 100);

        assertThat(springListenerLog.list).isEmpty();
        assertThat(output).doesNotContain("OrderImported");
    }

    @Test
    void theDiscardIsLoggedAtDebugLevel() {
        SPRING_LISTENER_LOGGER.setLevel(Level.DEBUG);

        importer.importOrder("Ada", 100);

        assertThat(springListenerLog.list)
                .extracting(ILoggingEvent::getLevel, NoTransactionNoListenerTest::firstWords)
                .containsExactly(tuple(Level.DEBUG, "No transaction is active - skipping"));
    }

    // --- Ways to make it loud ---

    @Test
    void mandatoryPropagationOnThePublisherThrowsWhenThereIsNoTransaction() {
        assertThatThrownBy(() -> importer.importOrderInCallersTransaction("Ada", 100))
                .isInstanceOf(IllegalTransactionStateException.class)
                .hasMessageContaining("No existing transaction found for transaction marked with propagation 'mandatory'");

        assertThat(orderRows()).isZero();
    }

    @Test
    void strictListenerThrowsWhenTheEventIsPublishedWithoutATransaction() {
        assertThatThrownBy(() -> importerWithStrictListener.importOrder("Ada", 100))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("was published outside a transaction");

        assertThat(orderRows()).isEqualTo(1);   // loud, but too late for the order: it was already committed
        assertThat(mailbox.sent()).isEmpty();
    }

    @Test
    void strictListenerStillRunsAfterCommitWhenThereIsATransaction() {
        Order order = importerWithStrictListener.importOrderInTransaction("Ada", 100);

        assertThat(mailbox.sent()).containsExactly("confirmation for order " + order.getId());
    }

    private static String firstWords(ILoggingEvent line) {
        return line
                .getFormattedMessage()
                .substring(0, "No transaction is active - skipping".length());
    }

    private int orderRows() {
        return jdbc.queryForObject("select count(*) from orders", Integer.class);
    }
}
