package dev.nothingthrew.case12_shutdown;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.NothingThrewApplication;
import dev.nothingthrew.TestcontainersConfiguration;
import dev.nothingthrew.case11_async.AsyncSwitchedOn;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

// Starts the application, hands it 20 mails of one second each, and shuts it down while 12 still wait in the queue.
// Spring Boot's default executor runs 8 at a time.
@ExtendWith(OutputCaptureExtension.class)
class QueuedAsyncWorkAtShutdownTest {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(TestcontainersConfiguration.POSTGRES);

    @BeforeAll
    static void startDatabase() {
        POSTGRES.start();
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.stop();
    }

    // The lead said the queue is dropped. It is not: with every setting at its default, shutdown waits for it.
    @Test
    void byDefaultTheQueuedMailsAreStillSentWhileTheApplicationShutsDown() throws Exception {
        SlowMailServer mailServer = sendTwentyReportsAndShutDown();

        assertThat(mailServer.delivered()).hasSize(20);
    }

    // The wait has a limit: spring.lifecycle.timeout-per-shutdown-phase, 30 seconds by default.
    // Here it is 1.5 seconds, so that 20 seconds of queued work do not fit.
    @Test
    void whenTheQueueOutlastsTheShutdownPhaseTheRestIsInterruptedOrNeverStarted(CapturedOutput output)
            throws Exception {
        SlowMailServer mailServer = sendTwentyReportsAndShutDown(
                "spring.lifecycle.timeout-per-shutdown-phase=1500ms");

        assertThat(mailServer.delivered()).hasSize(8);   // the first 8 finished
        assertThat(mailServer.started()).isEqualTo(16);  // the next 8 were interrupted, the last 4 never started
        assertThat(output)
                .containsPattern("INFO .* Shutdown phase .* ends with 1 bean still running after timeout of 1500ms: "
                        + "\\[applicationTaskExecutor\\]")
                .containsPattern("ERROR .* Unexpected exception occurred invoking async method")
                .contains("InterruptedException: sleep interrupted");
        assertThat(interruptedMailsInTheLog(output)).isEqualTo(8);   // the 4 that never started leave no line
    }

    @Test
    void withAwaitTerminationTheSameQueueIsSentInFull() throws Exception {
        SlowMailServer mailServer = sendTwentyReportsAndShutDown(
                "spring.lifecycle.timeout-per-shutdown-phase=1500ms",
                "spring.task.execution.shutdown.await-termination=true",
                "spring.task.execution.shutdown.await-termination-period=30s");

        assertThat(mailServer.delivered()).hasSize(20);
    }

    private SlowMailServer sendTwentyReportsAndShutDown(String... extraProperties) throws Exception {
        SlowMailServer mailServer;
        try (ConfigurableApplicationContext application = startApplication(extraProperties)) {
            mailServer = application.getBean(SlowMailServer.class);
            MonthlyReports reports = application.getBean(MonthlyReports.class);

            assertThat(reports.sendAll(20)).isEqualTo(20);   // accepted, nothing throws

            await().until(() -> mailServer.started() == 8);
        }
        return mailServer;
    }

    private static long interruptedMailsInTheLog(CapturedOutput output) {
        return output
                .getAll()
                .lines()
                .filter(line -> line.contains("Unexpected exception occurred invoking async method"))
                .count();
    }

    private ConfigurableApplicationContext startApplication(String... extraProperties) {
        return new SpringApplicationBuilder(NothingThrewApplication.class, AsyncSwitchedOn.class)
                .properties(
                        "spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "spring.datasource.username=" + POSTGRES.getUsername(),
                        "spring.datasource.password=" + POSTGRES.getPassword(),
                        "server.port=0")
                .properties(extraProperties)
                .run();
    }
}
