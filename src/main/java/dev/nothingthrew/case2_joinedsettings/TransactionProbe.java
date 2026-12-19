package dev.nothingthrew.case2_joinedsettings;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class TransactionProbe {

    private final JdbcTemplate jdbc;

    TransactionProbe(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Asks the database, on the connection of the current transaction.
    public TransactionSettings ask() {
        return jdbc.queryForObject(
                "select current_setting('transaction_isolation'), current_setting('transaction_read_only')",
                (row, rowNumber) -> new TransactionSettings(row.getString(1), "on".equals(row.getString(2))));
    }
}
