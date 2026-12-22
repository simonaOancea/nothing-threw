package dev.nothingthrew.case33_handoff;

import java.util.concurrent.CompletableFuture;

import dev.nothingthrew.case11_async.MailServer;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

// The mail server is slow, so the mail is sent on another thread. MailServer is the stand-in from case 11.
@Service
public class ConfirmationMailer {

    private final MailServer mailServer;

    ConfirmationMailer(MailServer mailServer) {
        this.mailServer = mailServer;
    }

    @Async
    public void send(String orderId) {
        mailServer.deliver("confirmation " + orderId);
    }

    @Async
    public CompletableFuture<Void> sendAndReport(String orderId) {
        mailServer.deliver("confirmation " + orderId);
        return CompletableFuture.completedFuture(null);
    }
}
