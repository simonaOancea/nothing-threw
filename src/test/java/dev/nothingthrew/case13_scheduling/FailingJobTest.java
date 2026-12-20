package dev.nothingthrew.case13_scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;

// A scheduled job that throws on every run.
// @DirtiesContext closes this application after the class, so its jobs stop and do not run under later tests.
@PlainSpringTest
@DirtiesContext
@Import({SchedulingSwitchedOn.class, NightlyCleanup.class})
@ExtendWith(OutputCaptureExtension.class)
class FailingJobTest {

    @Autowired
    NightlyCleanup cleanup;

    @Test
    void jobThatThrowsIsLoggedAndSimplyRunsAgainNextTime(CapturedOutput output) {
        int attemptsSoFar = cleanup.attempts();

        await().until(() -> cleanup.attempts() >= attemptsSoFar + 3);

        assertThat(output)
                .containsPattern("ERROR .* Unexpected error occurred in scheduled task")
                .contains("IllegalStateException: disk is full");
    }
}
