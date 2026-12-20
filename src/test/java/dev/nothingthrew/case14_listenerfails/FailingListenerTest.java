package dev.nothingthrew.case14_listenerfails;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Order;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// The same listener body three times. Only the listener annotation differs.
@PlainSpringTest
@Import({
        dev.nothingthrew.case14_listenerfails.aftercommit.ReserveStock.class,
        dev.nothingthrew.case14_listenerfails.beforecommit.ReserveStock.class})
@ExtendWith(OutputCaptureExtension.class)
class FailingListenerTest {

    @Autowired
    dev.nothingthrew.case14_listenerfails.inline.OrderService withEventListener;

    @Autowired
    dev.nothingthrew.case14_listenerfails.aftercommit.OrderService withAfterCommitListener;

    @Autowired
    dev.nothingthrew.case14_listenerfails.beforecommit.OrderService withBeforeCommitListener;

    @Autowired
    Warehouse warehouse;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("delete from orders");
        warehouse.reset();
    }

    @Test
    void whenTheWarehouseIsUpAllThreeVariantsReserveStock() {
        Order first = withEventListener.placeOrder("Ada", 100);
        Order second = withAfterCommitListener.placeOrder("Ada", 100);
        Order third = withBeforeCommitListener.placeOrder("Ada", 100);

        assertThat(warehouse.reserved()).containsExactly(first.getId(), second.getId(), third.getId());
        assertThat(orderRows()).isEqualTo(3);
    }

    @Test
    void failingEventListenerReachesTheCallerAndRollsTheOrderBack() {
        warehouse.goDown();

        assertThatThrownBy(() -> withEventListener.placeOrder("Ada", 100))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("warehouse is down");

        assertThat(orderRows()).isZero();
    }

    @Test
    void failingAfterCommitListenerNeverReachesTheCallerAndIsOnlyLogged(CapturedOutput output) {
        warehouse.goDown();

        Order order = withAfterCommitListener.placeOrder("Ada", 100);   // nothing throws

        assertThat(order.getId()).isNotNull();
        assertThat(orderRows()).isEqualTo(1);          // the order is committed
        assertThat(warehouse.reserved()).isEmpty();    // no stock was reserved for it
        assertThat(output)
                .containsPattern("ERROR .* TransactionSynchronization.afterCompletion threw exception")
                .contains("IllegalStateException: warehouse is down");
    }

    @Test
    void failingBeforeCommitListenerReachesTheCallerAndRollsTheOrderBack() {
        warehouse.goDown();

        assertThatThrownBy(() -> withBeforeCommitListener.placeOrder("Ada", 100))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("warehouse is down");

        assertThat(orderRows()).isZero();
    }

    private int orderRows() {
        return jdbc.queryForObject("select count(*) from orders", Integer.class);
    }
}
