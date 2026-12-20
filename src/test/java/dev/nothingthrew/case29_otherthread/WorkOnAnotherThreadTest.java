package dev.nothingthrew.case29_otherthread;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case11_async.AsyncSwitchedOn;
import dev.nothingthrew.domain.Order;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
@Import({AsyncSwitchedOn.class, ConfirmAfterCommit.class})
@ExtendWith(OutputCaptureExtension.class)
class WorkOnAnotherThreadTest {

    @Autowired
    OrderDesk orderDesk;

    @Autowired
    Outbox outbox;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("delete from orders");
        outbox.clear();
    }

    @Test
    void asyncMethodCalledInsideTheTransactionCannotFindTheOrderAndNoConfirmationGoesOut(CapturedOutput output)
            throws Exception {
        Order order = orderDesk.placeOrder("Ada", 100);   // nothing throws

        assertThat(orderRows()).isEqualTo(1);       // the order is there
        await().untilAsserted(() -> assertThat(outbox.attempts()).isEqualTo(1));
        assertThat(outbox.sent()).isEmpty();        // the confirmation is not
        assertThat(output)
                .containsPattern("ERROR .* Unexpected exception occurred invoking async method")
                .contains("NoSuchElementException");
        assertThat(order.getId()).isNotNull();
    }

    @Test
    void handingOverAfterTheCommitSendsTheConfirmation() throws Exception {
        Order order = orderDesk.placeOrderAndConfirmAfterCommit("Ada", 100);

        await().untilAsserted(() -> assertThat(outbox.sent())
                .containsExactly("confirmation for order " + order.getId()));
    }

    // 200 orders, the last one invalid, so the import throws and "rolls back".
    @Test
    void ordersSavedOnTheThreadsOfAParallelStreamSurviveTheRollback() {
        assertThatThrownBy(() -> orderDesk.importOrders(twoHundredTotalsTheLastOneZero()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(orderRows())
                .isGreaterThan(0)       // saved on other threads: each save committed on its own
                .isLessThan(200);       // saved on the caller's thread: rolled back
    }

    @Test
    void sameImportOnTheCallersThreadRollsEverythingBack() {
        assertThatThrownBy(() -> orderDesk.importOrdersOneByOne(twoHundredTotalsTheLastOneZero()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(orderRows()).isZero();
    }

    private static List<Integer> twoHundredTotalsTheLastOneZero() {
        List<Integer> totals = new ArrayList<>(IntStream
                .rangeClosed(1, 199)
                .boxed()
                .toList());
        totals.add(0);
        return totals;
    }

    private int orderRows() {
        return jdbc.queryForObject("select count(*) from orders", Integer.class);
    }
}
