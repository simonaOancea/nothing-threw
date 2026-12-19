package dev.nothingthrew.case7_rollbacktests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case5_aftercommit.fixed.OrderService;
import dev.nothingthrew.domain.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

// The code under test is the working variant of case 5: its listener writes an audit entry after commit.
@PlainSpringTest
class RollbackTestNeverRunsAfterCommitListenersTest {

    @Autowired
    OrderService orderService;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    @Transactional
    void inARollbackTestTheAfterCommitListenerNeverRuns() {
        Order order = orderService.placeOrder("Ada", 100);

        assertThat(auditEntriesFor(order)).isZero();   // nothing commits, so the listener is never called
    }

    @Test
    @Transactional
    void afterCommittingTheTestTransactionTheListenerHasRun() {
        Order order = orderService.placeOrder("Ada", 100);

        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertThat(auditEntriesFor(order)).isEqualTo(1);
    }

    private int auditEntriesFor(Order order) {
        return jdbc.queryForObject(
                "select count(*) from audit_log where message = ?",
                Integer.class,
                "order " + order.getId() + " placed");
    }
}
