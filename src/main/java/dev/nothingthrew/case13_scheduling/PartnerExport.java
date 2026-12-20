package dev.nothingthrew.case13_scheduling;

import org.springframework.scheduling.annotation.Scheduled;

// Deliberately not a @Component: a scheduled job would also run in every other case's tests.
// This case's tests add it with @Import.
public class PartnerExport {

    private final SlowPartner partner;

    PartnerExport(SlowPartner partner) {
        this.partner = partner;
    }

    @Scheduled(fixedDelay = 100)
    public void export() throws InterruptedException {
        partner.download();
    }
}
