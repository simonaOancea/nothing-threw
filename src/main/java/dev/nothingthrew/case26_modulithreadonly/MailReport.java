package dev.nothingthrew.case26_modulithreadonly;

import dev.nothingthrew.case26_modulithreadonly.Reports.ReportRequested;
import org.springframework.modulith.events.ApplicationModuleListener;

// Deliberately not a @Component: case 9 keeps a checked-in list of every transactional listener in the
// application, and this case must not change it. This case's tests add the listener with @Import.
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
