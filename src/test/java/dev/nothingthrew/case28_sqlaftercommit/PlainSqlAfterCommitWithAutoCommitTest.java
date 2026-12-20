package dev.nothingthrew.case28_sqlaftercommit;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

// The reference point: the pool's default, auto-commit on.
@PlainSpringTest
class PlainSqlAfterCommitWithAutoCommitTest {

    @Autowired
    dev.nothingthrew.case5_aftercommit.jdbc.OrderService withJdbc;

    @Autowired
    Environment environment;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void withThePoolsDefaultThePlainSqlWriteAfterCommitLands() {
        assertThat(environment.getProperty("spring.datasource.hikari.auto-commit")).isNull();

        Order order = withJdbc.placeOrder("Ada", 100);

        assertThat(jdbc.queryForObject(
                "select count(*) from audit_log where message = 'order " + order.getId() + " placed'",
                Integer.class)).isEqualTo(1);
    }
}
