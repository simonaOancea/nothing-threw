package dev.nothingthrew.case8_modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.ModulithTest;
import dev.nothingthrew.case8_modulith.Publications.Row;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.AbandonedEventPublications;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.test.context.TestPropertySource;

// New in Spring Modulith 2.2: give up on a publication after a number of attempts.
@ModulithTest
@TestPropertySource(properties = "spring.modulith.events.resubmission.abandon-after-attempts=2")
class AbandonAfterAttemptsTest {

    @Autowired
    OrderCompletion completion;

    @Autowired
    Warehouse warehouse;

    @Autowired
    FailedEventPublications failedPublications;

    @Autowired
    AbandonedEventPublications abandonedPublications;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        warehouse.reset();
        jdbc.update("delete from event_publication");
    }

    @Test
    void withAbandonAfterTwoAttemptsThePublicationIsAbandonedOnItsThirdFailure() throws InterruptedException {
        warehouse.goDown();
        completion.complete(1);
        await().untilAsserted(() -> assertThat(Publications.ofReserveStock(jdbc))
                .isEqualTo(new Row("FAILED", 1, false)));

        failedPublications.resubmit(ResubmissionOptions.defaults());
        await().untilAsserted(() -> assertThat(Publications.ofReserveStock(jdbc))
                .isEqualTo(new Row("FAILED", 2, false)));   // two attempts, and not abandoned yet

        failedPublications.resubmit(ResubmissionOptions.defaults());
        await().untilAsserted(() -> assertThat(Publications.ofReserveStock(jdbc))
                .isEqualTo(new Row("ABANDONED", 3, true)));

        warehouse.comeBackUp();
        failedPublications.resubmit(ResubmissionOptions.defaults());
        Thread.sleep(2_000);

        assertThat(warehouse.calls()).hasSize(3);   // the warehouse is back, but this order is never tried again
        assertThat(abandonedPublications.findAll()).hasSize(1);
    }
}
