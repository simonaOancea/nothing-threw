package dev.nothingthrew.case8_modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.NothingThrewApplication;
import dev.nothingthrew.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

// Starts the application, stops it, and starts it again against the same database.
@ExtendWith(OutputCaptureExtension.class)
class RepublishOnRestartTest {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(TestcontainersConfiguration.POSTGRES);

    @BeforeAll
    static void startDatabase() {
        POSTGRES.start();
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.stop();
    }

    @Test
    void failedPublicationStaysFailedAfterARestartByDefault(CapturedOutput output) throws InterruptedException {
        leaveOneFailedPublicationBehind();
        assertThat(output).contains("Shutting down with the following publications left unfinished:");

        try (ConfigurableApplicationContext restarted = startApplication()) {
            Thread.sleep(2_000);

            Warehouse warehouse = restarted.getBean(Warehouse.class);
            assertThat(warehouse.calls()).isEmpty();
            assertThat(status(restarted)).isEqualTo("FAILED");
        }
    }

    @Test
    void failedPublicationIsRunAgainAfterARestartWhenRepublishIsSwitchedOn() {
        leaveOneFailedPublicationBehind();

        try (ConfigurableApplicationContext restarted = startApplication(
                "spring.modulith.events.republish-outstanding-events-on-restart=true")) {

            awaitStatus(restarted, "COMPLETED");
            Warehouse warehouse = restarted.getBean(Warehouse.class);
            assertThat(warehouse.reserved()).containsExactly(1L);
        }
    }

    private void leaveOneFailedPublicationBehind() {
        try (ConfigurableApplicationContext firstRun = startApplication()) {
            JdbcTemplate jdbc = firstRun.getBean(JdbcTemplate.class);
            Warehouse warehouse = firstRun.getBean(Warehouse.class);
            OrderCompletion completion = firstRun.getBean(OrderCompletion.class);
            jdbc.update("delete from event_publication");
            warehouse.goDown();

            completion.complete(1);

            awaitStatus(firstRun, "FAILED");
        }
    }

    private ConfigurableApplicationContext startApplication(String... extraProperties) {
        return new SpringApplicationBuilder(NothingThrewApplication.class)
                .properties(
                        "spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "spring.datasource.username=" + POSTGRES.getUsername(),
                        "spring.datasource.password=" + POSTGRES.getPassword(),
                        "server.port=0")
                .properties(extraProperties)
                .run();
    }

    private void awaitStatus(ConfigurableApplicationContext application, String expected) {
        await()
                .untilAsserted(() -> assertThat(status(application)).isEqualTo(expected));
    }

    private String status(ConfigurableApplicationContext application) {
        return Publications.statusOfReserveStock(application.getBean(JdbcTemplate.class));
    }
}
