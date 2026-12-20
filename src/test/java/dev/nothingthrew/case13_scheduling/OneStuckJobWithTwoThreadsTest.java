package dev.nothingthrew.case13_scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

// The same two jobs with spring.task.scheduling.pool.size=2.
// @DirtiesContext closes this application after the class, so its jobs stop and do not run under later tests.
@PlainSpringTest
@DirtiesContext
@Import({SchedulingSwitchedOn.class, PartnerExport.class, PaymentReminders.class})
@TestPropertySource(properties = "spring.task.scheduling.pool.size=2")
class OneStuckJobWithTwoThreadsTest {

    @Autowired
    SlowPartner partner;

    @Autowired
    PaymentReminders reminders;

    @AfterEach
    void letThePartnerAnswerAgain() {
        partner.answerAgain();
    }

    @Test
    void withASecondSchedulerThreadTheRemindersKeepRunningWhileTheExportHangs() {
        partner.stopAnswering();
        await().until(partner::someoneIsWaiting);
        int runsWhenTheExportGotStuck = reminders.runs();

        await().until(() -> reminders.runs() >= runsWhenTheExportGotStuck + 10);

        assertThat(partner.someoneIsWaiting()).isTrue();   // the export is still stuck
    }
}
