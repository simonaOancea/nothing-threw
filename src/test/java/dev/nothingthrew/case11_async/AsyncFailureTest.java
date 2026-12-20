package dev.nothingthrew.case11_async;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;

@PlainSpringTest
@Import(AsyncSwitchedOn.class)
@ExtendWith(OutputCaptureExtension.class)
class AsyncFailureTest {

    @Autowired
    Registration registration;

    @Autowired
    WelcomeMailer mailer;

    @Autowired
    MailServer mailServer;

    @BeforeEach
    void reset() {
        mailServer.reset();
    }

    @Test
    void whenTheMailServerIsUpTheWelcomeMailGoesOutOnAnotherThread() {
        registration.register("ada@example.com");

        await().untilAsserted(() -> assertThat(mailServer.delivered()).containsExactly("welcome ada@example.com"));
        assertThat(mailServer.lastThread()).isNotEqualTo(currentThread());
    }

    @Test
    void failureInAnAsyncVoidMethodNeverReachesTheCallerAndIsOnlyLogged(CapturedOutput output) {
        mailServer.goDown();

        String answer = registration.register("ada@example.com");   // nothing throws

        assertThat(answer).isEqualTo("registered ada@example.com");
        await().untilAsserted(() -> assertThat(output)
                .containsPattern("ERROR .* Unexpected exception occurred invoking async method: "
                        + "public void dev.nothingthrew.case11_async.WelcomeMailer.send")
                .contains("IllegalStateException: mail server is down"));
        assertThat(mailServer.delivered()).isEmpty();
    }

    @Test
    void failureInAnAsyncMethodThatReturnsAFutureIsNotEvenLoggedWhenNobodyReadsTheFuture(CapturedOutput output)
            throws InterruptedException {
        mailServer.goDown();

        String answer = registration.registerWithTheMailerThatReturnsAFuture("ada@example.com");   // nothing throws

        assertThat(answer).isEqualTo("registered ada@example.com");
        await().untilAsserted(() -> assertThat(mailServer.attempts()).isEqualTo(1));
        Thread.sleep(500);   // time for a log line to appear, if there were one
        assertThat(output).doesNotContain("mail server is down");
        assertThat(output).doesNotContain("ERROR");
        assertThat(mailServer.delivered()).isEmpty();
    }

    @Test
    void futureCarriesTheFailureForACallerWhoAsks() {
        mailServer.goDown();

        CompletableFuture<Void> sending = mailer.sendAndReport("ada@example.com");

        assertThatThrownBy(sending::join)
                .isInstanceOf(CompletionException.class)
                .hasRootCauseMessage("mail server is down");
    }

    private static String currentThread() {
        return Thread
                .currentThread()
                .getName();
    }
}
