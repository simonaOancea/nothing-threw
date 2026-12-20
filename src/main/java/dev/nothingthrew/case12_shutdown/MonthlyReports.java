package dev.nothingthrew.case12_shutdown;

import org.springframework.stereotype.Service;

@Service
public class MonthlyReports {

    private final ReportMailer mailer;

    MonthlyReports(ReportMailer mailer) {
        this.mailer = mailer;
    }

    // Returns at once. Each mail is handed to Spring's task executor.
    public int sendAll(int numberOfReports) throws InterruptedException {
        for (int report = 1; report <= numberOfReports; report++) {
            mailer.send(report);
        }
        return numberOfReports;
    }
}
