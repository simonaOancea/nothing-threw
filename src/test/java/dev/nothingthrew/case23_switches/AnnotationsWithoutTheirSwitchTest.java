package dev.nothingthrew.case23_switches;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case11_async.MailServer;
import dev.nothingthrew.case11_async.WelcomeMailer;
import dev.nothingthrew.case13_scheduling.PaymentReminders;
import dev.nothingthrew.case22_caching.Price;
import dev.nothingthrew.case22_caching.PriceList;
import dev.nothingthrew.case22_caching.PriceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

// Four annotated methods from this project, in an application where none of the four switches is on.
// spring.modulith.moments.enabled=false, because Spring Modulith's Moments module would switch scheduling on.
@PlainSpringTest
@Import(PaymentReminders.class)
@TestPropertySource(properties = "spring.modulith.moments.enabled=false")
class AnnotationsWithoutTheirSwitchTest {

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
    void asyncMethodRunsOnTheCallersThread() {
        mailer.send("ada@example.com");

        assertThat(mailServer.lastThread()).isEqualTo(Thread.currentThread().getName());
    }

    @Test
    void retryableMethodIsCalledOnceAndTheFirstFailureReachesTheCaller() {
        partner.failTheFirst(2);   // the third call would answer

        assertThatThrownBy(() -> partnerClient.status())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("partner did not answer");

        assertThat(partner.calls()).isEqualTo(1);
    }

    @Test
    void cacheableMethodGoesToTheDatabaseEveryTime() {
        jdbc.update("delete from prices");
        prices.save(new Price("BOOK", 10));
        assertThat(priceList.priceOf("BOOK")).isEqualTo(10);

        jdbc.update("update prices set amount = 99 where sku = 'BOOK'");

        assertThat(priceList.priceOf("BOOK")).isEqualTo(99);
    }

    @Test
    void scheduledJobNeverRuns() throws InterruptedException {
        Thread.sleep(1_000);   // the job is due every 100 ms

        assertThat(reminders.runs()).isZero();
    }
}
