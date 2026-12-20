package dev.nothingthrew.case28_sqlaftercommit;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.AuditLog;
import dev.nothingthrew.domain.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

// The reference point: the pool's default, auto-commit on.
@PlainSpringTest
class PlainSqlAfterCommitWithAutoCommitTest {

    @Autowired
    dev.nothingthrew.case5_aftercommit.jdbc.OrderService withJdbc;

    @Autowired
    Environment environment;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AuditLog auditLog;

    @Autowired
    TransactionTemplate transaction;

    // Why it lands: right after the commit the connection is in auto-commit mode again, so a statement
    // that runs on it at that moment is committed on its own.
    @Test
    void rightAfterTheCommitTheConnectionIsInAutoCommitMode() {
        assertThat(ConnectionAfterCommit.autoCommitSeenAfterCommit(transaction, auditLog, jdbc)).isTrue();
    }

    @Test
    void withThePoolsDefaultThePlainSqlWriteAfterCommitLands() {
        assertThat(environment.getProperty("spring.datasource.hikari.auto-commit")).isNull();

        Order order = withJdbc.placeOrder("Ada", 100);

        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where message = 'order " + order.getId() + " placed'",
                Integer.class)).isEqualTo(1);
    }
}
