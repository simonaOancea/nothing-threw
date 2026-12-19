package dev.nothingthrew.case2_joinedsettings;

/** What PostgreSQL itself reports about the transaction a query runs in. */
public record TransactionSettings(String isolation, boolean readOnly) {
}
