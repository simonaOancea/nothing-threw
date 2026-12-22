package dev.nothingthrew.case13_scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

// The same jobs with spring.threads.virtual.enabled=true, plus one job at a fixed rate.
// @DirtiesContext closes this application after the class, so its jobs stop and do not run under later tests.
@PlainSpringTest
@DirtiesContext
@Import({SchedulingSwitchedOn.class, PartnerExport.class, PaymentReminders.class, StockSync.class})
@TestPropertySource(properties = "spring.threads.virtual.enabled=true")
class OneStuckJobWithVirtualThreadsTest {

    @Autowired
    SlowPartner partner;

    @Autowired
    PaymentReminders reminders;   // fixedDelay = 100

    @Autowired
    StockSync stockSync;          // fixedRate = 100

    @Autowired
    TaskScheduler scheduler;

    @AfterEach
    void letThePartnerAnswerAgain() {
        partner.answerAgain();
    }

    @Test
    void withVirtualThreadsSpringBootUsesAnotherScheduler() {
        assertThat(scheduler).isInstanceOf(SimpleAsyncTaskScheduler.class);
    }

    @Test
    void withVirtualThreadsAHangingFixedDelayJobStillStopsTheOtherFixedDelayJob() throws Exception {
        await().until(() -> reminders.runs() >= 3 && partner.downloads() >= 3);   // both jobs run every 100 ms

        partner.stopAnswering();
        await().until(partner::someoneIsWaiting);   // the export job is now stuck inside download()
        int runsWhenTheExportGotStuck = reminders.runs();

        Thread.sleep(2_000);   // about 20 reminder runs are due in this time

        assertThat(reminders.runs()).isEqualTo(runsWhenTheExportGotStuck);
    }

    @Test
    void withVirtualThreadsAFixedRateJobKeepsRunningWhileTheFixedDelayJobHangs() {
        await().until(() -> stockSync.runs() >= 3 && partner.downloads() >= 3);

        partner.stopAnswering();
        await().until(partner::someoneIsWaiting);
        int runsWhenTheExportGotStuck = stockSync.runs();

        await().until(() -> stockSync.runs() >= runsWhenTheExportGotStuck + 10);

        assertThat(partner.someoneIsWaiting()).isTrue();   // the export is still stuck
    }
}
