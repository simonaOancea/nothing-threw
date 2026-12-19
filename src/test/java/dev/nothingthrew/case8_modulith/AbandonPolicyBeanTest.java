package dev.nothingthrew.case8_modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.ModulithTest;
import dev.nothingthrew.case8_modulith.OrderCompletion.OrderCompleted;
import dev.nothingthrew.case8_modulith.Publications.Row;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.AbandonPolicy;
import org.springframework.modulith.events.AbandonPolicy.Decision;

// New in Spring Modulith 2.2: an AbandonPolicy bean decides, at the moment a listener fails.
@ModulithTest
class AbandonPolicyBeanTest {

    @TestConfiguration
    static class Policy {

        @Bean
        AbandonPolicy giveUpOnStockReservationsStraightAway() {
            return publication -> publication.getEvent() instanceof OrderCompleted
                    ? Decision.ABANDON
                    : Decision.DEFAULT;
        }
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

    @Test
    void policyBeanAbandonsThePublicationOnItsFirstFailure() {
        warehouse.goDown();

        completion.complete(1);

        awaitRow(new Row("ABANDONED", 1, true));
    }

    private void awaitRow(Row expected) {
        await()
                .untilAsserted(() -> assertThat(Publications.ofReserveStock(jdbc)).isEqualTo(expected));
    }
}
