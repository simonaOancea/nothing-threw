package dev.nothingthrew.leads_dropped;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

// Leads that were checked and not kept as cases. Each test states what happens.
@PlainSpringTest
class DroppedLeadsTest {

    @Autowired
    CustomerRepository customers;

    @Autowired
    SlowReport report;

    @Autowired
    JdbcTemplate jdbc;

    // Reproduces, and is documented: "If the entity is not found in the persistence store it is silently ignored."
    // Dropped because nothing is lost: the row the caller wanted gone is not there.
    @Test
    void deletingAnIdThatDoesNotExistThrowsNothing() {
        assertThatCode(() -> customers.deleteById(999_999_999L)).doesNotThrowAnyException();
    }

    // Reproduces: timeout = 1, the method runs for two seconds, and the transaction commits.
    // Dropped because the effect is on how long a connection is held, not on the data.
    @Test
    void transactionTimeoutIsNotEnforcedWhenTheSlowWorkComesAfterTheLastStatement() throws Exception {
        report.buildSlowlyAfterTheLastStatement("slow after");   // nothing throws

        assertThat(rows("slow after")).isEqualTo(1);
    }

    @Test
    void transactionTimeoutIsEnforcedWhenAStatementRunsAfterTheDeadline() {
        assertThatThrownBy(() -> report.buildSlowlyBeforeTheLastStatement("slow before"))
                .hasMessageContaining("Transaction timeout expired");

        assertThat(rows("slow before")).isZero();
    }

    private int rows(String message) {
        return jdbc.queryForObject("select count(*) from audit_log where message = ?", Integer.class, message);
    }
}
