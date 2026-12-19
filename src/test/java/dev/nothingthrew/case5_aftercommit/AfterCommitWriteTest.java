package dev.nothingthrew.case5_aftercommit;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
@ExtendWith(OutputCaptureExtension.class)
class AfterCommitWriteTest {

    @Autowired
    dev.nothingthrew.case5_aftercommit.broken.OrderService broken;

    @Autowired
    dev.nothingthrew.case5_aftercommit.fixed.OrderService fixed;

    @Autowired
    dev.nothingthrew.case5_aftercommit.flushed.OrderService flushed;

    @Autowired
    dev.nothingthrew.case5_aftercommit.jdbc.OrderService withJdbc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        jdbc.update("delete from audit_log");
        jdbc.update("delete from orders");
    }

    @Test
    void saveInATransactionalServiceCalledAfterCommitNeverReachesTheDatabase() {
        broken.placeOrder("Ada", 100);   // nothing throws

        assertThat(count("orders")).isEqualTo(1);
        assertThat(count("audit_log")).isZero();
    }

    @Test
    void requiresNewOnTheServiceWritesTheAuditEntry() {
        fixed.placeOrder("Ada", 100);

        assertThat(count("orders")).isEqualTo(1);
        assertThat(count("audit_log")).isEqualTo(1);
    }

    // An explicit flush does fail, but the caller never sees it: the failure only goes to the log.
    @Test
    void explicitFlushAfterCommitFailsButTheFailureIsOnlyLogged(CapturedOutput output) {
        flushed.placeOrder("Ada", 100);   // still nothing throws

        assertThat(count("orders")).isEqualTo(1);
        assertThat(count("audit_log")).isZero();
        assertThat(output)
                .contains("ERROR")
                .contains("TransactionSynchronization.afterCompletion threw exception")
                .contains("InvalidDataAccessApiUsageException: No active transaction");
    }

    // The same listener and the same @Transactional service, writing with plain SQL instead of JPA.
    @Test
    void plainSqlWriteAfterCommitDoesReachTheDatabase() {
        withJdbc.placeOrder("Ada", 100);

        assertThat(count("orders")).isEqualTo(1);
        assertThat(count("audit_log")).isEqualTo(1);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
