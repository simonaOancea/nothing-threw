package dev.nothingthrew.case8_modulith;

import org.springframework.jdbc.core.JdbcTemplate;

/** Reads Spring Modulith's event_publication table directly, the row that belongs to the ReserveStock listener. */
final class Publications {

    record Row(String status, int attempts, boolean hasCompletionDate) {
    }

    private Publications() {
    }

    static Row ofReserveStock(JdbcTemplate jdbc) {
        return jdbc.queryForObject(
                "select status, completion_attempts, completion_date is not null "
                        + "from event_publication where listener_id like '%ReserveStock.on(%'",
                (row, rowNumber) -> new Row(row.getString(1), row.getInt(2), row.getBoolean(3)));
    }

    static String statusOfReserveStock(JdbcTemplate jdbc) {
        return jdbc
                .queryForList(
                        "select status from event_publication where listener_id like '%ReserveStock.on(%'",
                        String.class)
                .stream()
                .findFirst()
                .orElse("no row");
    }
}
