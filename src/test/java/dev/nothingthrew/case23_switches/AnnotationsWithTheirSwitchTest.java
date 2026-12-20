package dev.nothingthrew.case23_switches;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case11_async.AsyncSwitchedOn;
import dev.nothingthrew.case11_async.MailServer;
import dev.nothingthrew.case11_async.WelcomeMailer;
import dev.nothingthrew.case13_scheduling.PaymentReminders;
import dev.nothingthrew.case13_scheduling.SchedulingSwitchedOn;
import dev.nothingthrew.case22_caching.CachingSwitchedOn;
import dev.nothingthrew.case22_caching.Price;
import dev.nothingthrew.case22_caching.PriceList;
import dev.nothingthrew.case22_caching.PriceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

// The same four methods with the four switches on.
// @DirtiesContext closes this application after the class, so its scheduled job does not run under later tests.
@PlainSpringTest
@DirtiesContext
@Import({AsyncSwitchedOn.class, SchedulingSwitchedOn.class, CachingSwitchedOn.class, ResilienceSwitchedOn.class,
        PaymentReminders.class})
@TestPropertySource(properties = "spring.modulith.moments.enabled=false")
class AnnotationsWithTheirSwitchTest {

    @Autowired
    WelcomeMailer mailer;

    @Autowired
    MailServer mailServer;

    @Autowired
    PartnerClient partnerClient;

    @Autowired
    FlakyPartner partner;

    @Autowired
    PriceList priceList;

    @Autowired
    PriceRepository prices;

    @Autowired
    PaymentReminders reminders;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        mailServer.reset();
    }

    @Test
    void asyncMethodRunsOnAnotherThread() {
        mailer.send("ada@example.com");

        await().untilAsserted(() -> assertThat(mailServer.delivered()).hasSize(1));
        assertThat(mailServer.lastThread()).isNotEqualTo(Thread.currentThread().getName());
    }

    @Test
    void retryableMethodIsCalledAgainUntilThePartnerAnswers() {
        partner.failTheFirst(2);

        assertThat(partnerClient.status()).isEqualTo("UP");

        assertThat(partner.calls()).isEqualTo(3);
    }

    @Test
    void cacheableMethodAnswersFromTheCache() {
        jdbc.update("delete from prices");
        prices.save(new Price("BOOK", 10));
        assertThat(priceList.priceOf("BOOK")).isEqualTo(10);

        jdbc.update("update prices set amount = 99 where sku = 'BOOK'");

        assertThat(priceList.priceOf("BOOK")).isEqualTo(10);
    }

    @Test
    void scheduledJobRuns() {
        await().until(() -> reminders.runs() >= 3);
    }
}
