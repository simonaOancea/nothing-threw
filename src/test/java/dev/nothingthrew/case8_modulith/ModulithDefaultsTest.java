package dev.nothingthrew.case8_modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.ModulithTest;
import dev.nothingthrew.case8_modulith.Publications.Row;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;

// Spring Modulith's event publication registry with every setting at its default.
@ModulithTest
@ExtendWith(OutputCaptureExtension.class)
class ModulithDefaultsTest {

    @Autowired
    OrderCompletion completion;

    @Autowired
    Warehouse warehouse;

    @Autowired
    FailedEventPublications failedPublications;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        warehouse.reset();
        jdbc.update("delete from event_publication");
    }

    @AfterEach
    void letHangingListenersFinish() {
        warehouse.stopHanging();
    }

    @Test
    void successfulListenerCompletesThePublicationAndTheRowStaysInTheTable() {
        completion.complete(1);

        await().untilAsserted(() -> assertThat(status()).isEqualTo("COMPLETED"));
        assertThat(Publications.ofReserveStock(jdbc)).isEqualTo(new Row("COMPLETED", 1, true));
        assertThat(warehouse.reserved()).containsExactly(1L);
    }

    @Test
    void failingListenerLeavesAFailedPublicationWhileTheCallerSeesNothing(CapturedOutput output) {
        warehouse.goDown();

        completion.complete(1);   // nothing throws

        await().untilAsserted(() -> assertThat(status()).isEqualTo("FAILED"));
        assertThat(Publications.ofReserveStock(jdbc)).isEqualTo(new Row("FAILED", 1, false));
        assertThat(output)
                .contains("failed with message warehouse is down. Leaving event publication uncompleted.")
                .contains("Unexpected exception occurred invoking async method");
    }

    @Test
    void nothingRetriesTheFailedPublicationByDefault() throws InterruptedException {
        warehouse.goDown();
        completion.complete(1);
        await().untilAsserted(() -> assertThat(status()).isEqualTo("FAILED"));
        warehouse.comeBackUp();

        Thread.sleep(3_000);   // the warehouse is back, and nobody calls it again

        assertThat(warehouse.calls()).hasSize(1);
        assertThat(status()).isEqualTo("FAILED");
    }

    @Test
    void hangingListenerStaysInProcessingByDefault() throws InterruptedException {
        warehouse.hang();
        completion.complete(1);
        await().untilAsserted(() -> assertThat(status()).isEqualTo("PROCESSING"));

        Thread.sleep(3_000);   // no staleness monitor by default: nobody marks it as failed

        assertThat(status()).isEqualTo("PROCESSING");
    }

    @Test
    void resubmitRunsTheFailedListenerAgainAndCompletesThePublication() {
        warehouse.goDown();
        completion.complete(1);
        await().untilAsserted(() -> assertThat(status()).isEqualTo("FAILED"));
        warehouse.comeBackUp();

        failedPublications.resubmit(ResubmissionOptions.defaults());

        await().untilAsserted(() -> assertThat(status()).isEqualTo("COMPLETED"));
        assertThat(Publications.ofReserveStock(jdbc)).isEqualTo(new Row("COMPLETED", 2, true));
        assertThat(warehouse.reserved()).containsExactly(1L);
    }

    @Test
    void resubmitWhileTheListenerStillFailsLeavesItFailedHoweverOftenYouTry() {
        warehouse.goDown();
        completion.complete(1);
        await().untilAsserted(() -> assertThat(status()).isEqualTo("FAILED"));

        for (int attempt = 2; attempt <= 4; attempt++) {
            int expectedAttempts = attempt;
            failedPublications.resubmit(ResubmissionOptions.defaults());
            await().untilAsserted(() -> assertThat(Publications.ofReserveStock(jdbc))
                    .isEqualTo(new Row("FAILED", expectedAttempts, false)));
        }

        assertThat(warehouse.calls()).hasSize(4);   // no abandon policy by default: it never gives up
    }

    // A side observation: this table was created by Hibernate (ddl-auto), not from Modulith's reference schema.
    @Test
    void tableCreatedByHibernateLimitsTheSerializedEventTo255Characters() {
        Integer length = jdbc.queryForObject(
                "select character_maximum_length from information_schema.columns "
                        + "where table_name = 'event_publication' and column_name = 'serialized_event'",
                Integer.class);

        assertThat(length).isEqualTo(255);   // the reference schema declares this column as TEXT
    }

    private String status() {
        return Publications.statusOfReserveStock(jdbc);
    }
}
