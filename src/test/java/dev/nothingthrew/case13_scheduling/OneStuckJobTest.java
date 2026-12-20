package dev.nothingthrew.case13_scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.core.env.Environment;

// Two scheduled jobs, every setting at its default. One of them calls a partner that stops answering.
// @DirtiesContext closes this application after the class, so its jobs stop and do not run under later tests.
@PlainSpringTest
@DirtiesContext
@Import({SchedulingSwitchedOn.class, PartnerExport.class, PaymentReminders.class})
@ExtendWith(OutputCaptureExtension.class)
class OneStuckJobTest {

    @Autowired
    SlowPartner partner;

    @Autowired
    PaymentReminders reminders;

    @Autowired
    Environment environment;

    @AfterEach
    void letThePartnerAnswerAgain() {
        partner.answerAgain();
    }

    @Test
    void whileOneJobHangsNoOtherScheduledJobRunsAndNothingIsLogged(CapturedOutput output) throws Exception {
        await().until(() -> reminders.runs() >= 3 && partner.downloads() >= 3);   // both jobs run every 100 ms

        partner.stopAnswering();
        await().until(partner::someoneIsWaiting);   // the export job is now stuck inside download()
        int runsWhenTheExportGotStuck = reminders.runs();
        int logLengthWhenTheExportGotStuck = output
                .getAll()
                .length();

        Thread.sleep(2_000);   // about 20 reminder runs are due in this time

        assertThat(reminders.runs()).isEqualTo(runsWhenTheExportGotStuck);
        String loggedWhileStuck = output
                .getAll()
                .substring(logLengthWhenTheExportGotStuck);
        assertThat(loggedWhileStuck).isEmpty();
    }

    @Test
    void remindersStartAgainOnlyWhenTheStuckJobReturns() {
        partner.stopAnswering();
        await().until(partner::someoneIsWaiting);
        int runsWhenTheExportGotStuck = reminders.runs();

        partner.answerAgain();

        await().until(() -> reminders.runs() > runsWhenTheExportGotStuck);
    }

    @Test
    void noSchedulingPropertyIsSetInThisApplication() {
        assertThat(environment.getProperty("spring.task.scheduling.pool.size")).isNull();
        assertThat(environment.getProperty("spring.threads.virtual.enabled")).isNull();
    }
}
