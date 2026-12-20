package dev.nothingthrew.case11_async;

import java.util.concurrent.CompletableFuture;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class WelcomeMailer {

    private final MailServer mailServer;

    WelcomeMailer(MailServer mailServer) {
        this.mailServer = mailServer;
    }

    // void: a failure goes to Spring's AsyncUncaughtExceptionHandler, which logs it.
    @Async
    public void send(String email) {
        mailServer.deliver("welcome " + email);
    }

    // A Future: a failure goes into the Future, and nowhere else.
    @Async
    public CompletableFuture<Void> sendAndReport(String email) {
        mailServer.deliver("welcome " + email);
        return CompletableFuture.completedFuture(null);
    }
}
