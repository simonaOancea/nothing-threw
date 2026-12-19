package dev.nothingthrew.case8_modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.ModulithTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

// The same staleness properties, with Spring Modulith's Moments module switched off.
// Moments is the only thing in this application that enables Spring's scheduling.
@ModulithTest
@TestPropertySource(properties = {
        "spring.modulith.events.staleness.processing=1s",
        "spring.modulith.events.staleness.check-interval=1s",
        "spring.modulith.moments.enabled=false"
})
class StalenessMonitorWithoutSchedulingTest {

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
    void withoutSchedulingTheStalenessPropertiesDoNothing() throws InterruptedException {
        warehouse.hang();
        completion.complete(1);
        awaitStatus("PROCESSING");

        Thread.sleep(4_000);   // four check intervals, four times the staleness limit

        assertThat(status()).isEqualTo("PROCESSING");
    }

    private void awaitStatus(String expected) {
        await()
                .untilAsserted(() -> assertThat(status()).isEqualTo(expected));
    }

    private String status() {
        return Publications.statusOfReserveStock(jdbc);
    }
}
