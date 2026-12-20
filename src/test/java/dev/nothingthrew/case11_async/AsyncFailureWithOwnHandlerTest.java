package dev.nothingthrew.case11_async;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case11_async.loud.AsyncFailures;
import dev.nothingthrew.case11_async.loud.RecordAsyncFailures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

// Same code, with an AsyncUncaughtExceptionHandler of your own.
@PlainSpringTest
@Import({AsyncSwitchedOn.class, RecordAsyncFailures.class})
class AsyncFailureWithOwnHandlerTest {

    @Autowired
    Registration registration;

    @Autowired
    MailServer mailServer;

    @Autowired
    AsyncFailures recorded;

    @BeforeEach
    void reset() {
        mailServer.reset();
        recorded.clear();
        mailServer.goDown();
    }

    @Test
    void ownHandlerIsToldAboutTheFailureInTheVoidMethod() {
        registration.register("ada@example.com");

        await().untilAsserted(() -> assertThat(recorded.all()).containsExactly("send: mail server is down"));
    }

    @Test
    void ownHandlerIsNeverToldAboutTheFailureInTheMethodThatReturnsAFuture() throws InterruptedException {
        registration.registerWithTheMailerThatReturnsAFuture("ada@example.com");

        await().untilAsserted(() -> assertThat(mailServer.attempts()).isEqualTo(1));
        Thread.sleep(500);   // time for the handler to be called, if it were
        assertThat(recorded.all()).isEmpty();
    }
}
