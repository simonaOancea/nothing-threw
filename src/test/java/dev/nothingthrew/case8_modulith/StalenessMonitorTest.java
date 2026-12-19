package dev.nothingthrew.case8_modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.ModulithTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.test.context.TestPropertySource;

// Two properties switch the staleness monitor on.
@ModulithTest
@TestPropertySource(properties = {
        "spring.modulith.events.staleness.processing=1s",
        "spring.modulith.events.staleness.check-interval=1s"
})
class StalenessMonitorTest {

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
    void stalenessMonitorMarksAHangingPublicationAsFailed() {
        warehouse.hang();
        completion.complete(1);
        await().untilAsserted(() -> assertThat(status()).isEqualTo("PROCESSING"));

        await().untilAsserted(() -> assertThat(status()).isEqualTo("FAILED"));

        assertThat(warehouse.reserved()).isEmpty();   // the listener has not finished, it is still hanging
    }

    // The monitor only marks. Running the listener again is still your call.
    @Test
    void afterTheMonitorMarkedItFailedResubmitRunsTheListenerASecondTime() {
        warehouse.hang();
        completion.complete(1);
        await().untilAsserted(() -> assertThat(status()).isEqualTo("FAILED"));

        failedPublications.resubmit(ResubmissionOptions.defaults());
        await().untilAsserted(() -> assertThat(warehouse.calls()).hasSize(2));
        warehouse.stopHanging();

        await().untilAsserted(() -> assertThat(status()).isEqualTo("COMPLETED"));
        assertThat(warehouse.reserved()).containsExactly(1L, 1L);   // the hanging call and the resubmitted one
    }

    private String status() {
        return Publications.statusOfReserveStock(jdbc);
    }
}
