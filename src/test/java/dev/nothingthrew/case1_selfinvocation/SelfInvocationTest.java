package dev.nothingthrew.case1_selfinvocation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
class SelfInvocationTest {

    @Autowired
    SelfCallingOrderService selfCalling;

    @Autowired
    DelegatingOrderService delegating;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        jdbc.update("delete from audit_log");
        jdbc.update("delete from orders");
    }

    // The test a team would naturally write. It stays green: on the happy path the audit row is there.
    @Test
    void happyPathLooksFine_orderAndAuditRowAreBothWritten() {
        selfCalling.placeOrder("Ada", 100);

        assertThat(count("orders")).isEqualTo(1);
        assertThat(count("audit_log")).isEqualTo(1);
    }

    @Test
    void selfInvokedRequiresNewAuditRollsBackTogetherWithTheOrder() {
        assertThatThrownBy(() -> selfCalling.placeOrder("Ada", 5_000))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(count("orders")).isZero();
        assertThat(count("audit_log")).isZero();   // REQUIRES_NEW was declared, but no new transaction ran
    }

    @Test
    void requiresNewAuditCalledThroughAnotherBeanSurvivesTheRollback() {
        assertThatThrownBy(() -> delegating.placeOrder("Ada", 5_000))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(count("orders")).isZero();
        assertThat(count("audit_log")).isEqualTo(1);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
