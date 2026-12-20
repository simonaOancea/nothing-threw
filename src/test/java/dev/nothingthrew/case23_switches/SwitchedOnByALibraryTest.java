package dev.nothingthrew.case23_switches;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.ModulithTest;
import dev.nothingthrew.case11_async.MailServer;
import dev.nothingthrew.case11_async.WelcomeMailer;
import dev.nothingthrew.case13_scheduling.PaymentReminders;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;

// The application exactly as its classpath configures it. This project has no @EnableAsync and no
// @EnableScheduling of its own. Spring Modulith's starters bring both.
// @DirtiesContext closes this application after the class, so its scheduled job does not run under later tests.
@ModulithTest
@DirtiesContext
@Import(PaymentReminders.class)
class SwitchedOnByALibraryTest {

    @Autowired
    WelcomeMailer mailer;

    @Autowired
    MailServer mailServer;

    @Autowired
    PaymentReminders reminders;

    @BeforeEach
    void reset() {
        mailServer.reset();
    }

    @Test
    void asyncMethodRunsOnAnotherThreadBecauseSpringModulithsEventRegistrySwitchedAsyncOn() {
        mailer.send("ada@example.com");

        await().untilAsserted(() -> assertThat(mailServer.delivered()).hasSize(1));
        assertThat(mailServer.lastThread()).isNotEqualTo(Thread.currentThread().getName());
    }

    @Test
    void scheduledJobRunsBecauseSpringModulithsMomentsModuleSwitchedSchedulingOn() {
        await().until(() -> reminders.runs() >= 3);
    }
}
