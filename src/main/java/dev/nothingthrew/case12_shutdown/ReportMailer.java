package dev.nothingthrew.case12_shutdown;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class ReportMailer {

    private final SlowMailServer mailServer;

    ReportMailer(SlowMailServer mailServer) {
        this.mailServer = mailServer;
    }

    @Async
    public void send(int reportNumber) throws InterruptedException {
        mailServer.deliver(reportNumber);
    }
}
