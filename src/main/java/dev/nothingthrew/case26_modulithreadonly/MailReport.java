package dev.nothingthrew.case26_modulithreadonly;

import dev.nothingthrew.case26_modulithreadonly.Reports.ReportRequested;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
public class MailReport {

    private final ReportMailbox mailbox;

    MailReport(ReportMailbox mailbox) {
        this.mailbox = mailbox;
    }

    @ApplicationModuleListener   // after commit, on another thread, tracked by Spring Modulith's registry
    public void on(ReportRequested event) {
        mailbox.send(event.name() + ": " + event.orders() + " orders");
    }
}
