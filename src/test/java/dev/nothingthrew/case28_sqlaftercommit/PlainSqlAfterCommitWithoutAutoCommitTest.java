package dev.nothingthrew.case28_sqlaftercommit;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

// Case 5 showed that plain SQL written after commit does reach the database. This is the same code from case 5
// (jdbc.OrderService, its after-commit listener and its @Transactional AuditService) with one pool setting changed:
// connections are handed out with auto-commit off.
@PlainSpringTest
@TestPropertySource(properties = "spring.datasource.hikari.auto-commit=false")
class PlainSqlAfterCommitWithoutAutoCommitTest {

    @Autowired
    dev.nothingthrew.case5_aftercommit.jdbc.OrderService withJdbc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void withAutoCommitOffInThePoolThePlainSqlWriteAfterCommitIsLostToo() {
        Order order = withJdbc.placeOrder("Ada", 100);   // nothing throws

        assertThat(count("select count(*) from orders where id = " + order.getId())).isEqualTo(1);
        assertThat(count("select count(*) from audit_log where message = 'order " + order.getId() + " placed'"))
                .isZero();
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
