package dev.nothingthrew.case6_notransaction;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.ModulithTest;
import dev.nothingthrew.domain.Order;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

// Case 6 again, this time with Spring Modulith's event publication registry switched on (its default).
@ModulithTest
class DiscardedEventWithModulithRegistryTest {

    @Autowired
    OrderImporter importer;

    @Autowired
    Mailbox mailbox;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        mailbox.clear();
        jdbc.update("delete from event_publication");
    }

    @Test
    void withTheRegistryTheDiscardedEventLeavesAPublishedRowBehind() {
        Order order = importer.importOrder("Ada", 100);   // no transaction, nothing throws

        assertThat(mailbox.sent()).doesNotContain("confirmation for order " + order.getId());   // still discarded
        assertThat(jdbc.queryForMap(
                "select status, completion_date from event_publication where listener_id like '%SendConfirmationEmail.on(%'"))
                .containsEntry("status", "PUBLISHED")
                .containsEntry("completion_date", null);
    }
}
