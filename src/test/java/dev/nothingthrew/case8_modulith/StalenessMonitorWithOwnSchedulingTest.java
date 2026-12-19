package dev.nothingthrew.case8_modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.ModulithTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.test.context.TestPropertySource;

// Moments still switched off, but the application enables scheduling itself.
@ModulithTest
@TestPropertySource(properties = {
        "spring.modulith.events.staleness.processing=1s",
        "spring.modulith.events.staleness.check-interval=1s",
        "spring.modulith.moments.enabled=false"
})
class StalenessMonitorWithOwnSchedulingTest {

    @TestConfiguration
    @EnableScheduling
    static class Scheduling {
    }

    @Autowired
    OrderCompletion completion;

    @Autowired
    Warehouse warehouse;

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
    void withEnableSchedulingTheStalenessMonitorRunsAgain() {
        warehouse.hang();
        completion.complete(1);
        awaitStatus("PROCESSING");

        awaitStatus("FAILED");
    }

    private void awaitStatus(String expected) {
        await()
                .untilAsserted(() -> assertThat(status()).isEqualTo(expected));
    }

    private String status() {
        return Publications.statusOfReserveStock(jdbc);
    }
}
