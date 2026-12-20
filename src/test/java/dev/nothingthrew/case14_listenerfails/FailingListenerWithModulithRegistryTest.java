package dev.nothingthrew.case14_listenerfails;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import dev.nothingthrew.ModulithTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// The same failing after-commit listener, with Spring Modulith's event publication registry switched on.
@ModulithTest
@Import(dev.nothingthrew.case14_listenerfails.aftercommit.ReserveStock.class)
class FailingListenerWithModulithRegistryTest {

    @Autowired
    dev.nothingthrew.case14_listenerfails.aftercommit.OrderService withAfterCommitListener;

    @Autowired
    Warehouse warehouse;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("delete from event_publication");
        jdbc.update("delete from orders");
        warehouse.reset();
    }

    @Test
    void withTheRegistryTheCallerStillSeesNothingButAFailedRowStaysBehind() {
        warehouse.goDown();

        withAfterCommitListener.placeOrder("Ada", 100);   // still nothing throws

        List<String> statuses = jdbc.queryForList(
                "select status from event_publication where listener_id like '%case14_listenerfails.aftercommit%'",
                String.class);
        assertThat(statuses).containsExactly("FAILED");
    }
}
