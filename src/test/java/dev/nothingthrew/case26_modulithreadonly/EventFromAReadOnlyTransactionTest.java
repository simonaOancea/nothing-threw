package dev.nothingthrew.case26_modulithreadonly;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.util.List;

import dev.nothingthrew.ModulithTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// Spring Modulith's event publication registry is on, with its defaults.
@ModulithTest
@Import(MailReport.class)
class EventFromAReadOnlyTransactionTest {

    @Autowired
    Reports reports;

    @Autowired
    ReportMailbox mailbox;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("delete from event_publication");
        mailbox.reset();
    }

    // The settled behaviour, as a reference point: a failed listener leaves a FAILED row to retry from.
    @Test
    void fromAReadWriteTransactionAFailedListenerLeavesAFailedRow() {
        mailbox.goDown();

        reports.requestOrderReportInAReadWriteTransaction("weekly");

        await().untilAsserted(() -> assertThat(publicationStatuses()).containsExactly("FAILED"));
    }

    @Test
    void fromAReadOnlyTransactionTheListenerStillRunsButNoPublicationRowIsEverWritten() throws Exception {
        reports.requestOrderReport("weekly");

        await().untilAsserted(() -> assertThat(mailbox.sent()).hasSize(1));   // the listener ran
        Thread.sleep(500);
        assertThat(publicationStatuses()).isEmpty();                          // the registry has no trace of it
    }

    @Test
    void fromAReadOnlyTransactionAFailedListenerLeavesNothingToRetryFrom() throws Exception {
        mailbox.goDown();

        reports.requestOrderReport("weekly");   // nothing throws

        await().untilAsserted(() -> assertThat(mailbox.attempts()).isEqualTo(1));   // the listener ran and failed
        Thread.sleep(500);
        assertThat(mailbox.sent()).isEmpty();
        assertThat(publicationStatuses()).isEmpty();                                // and no row says so
    }

    private List<String> publicationStatuses() {
        return jdbc.queryForList(
                "select status from event_publication where listener_id like '%case26_modulithreadonly%'",
                String.class);
    }
}
