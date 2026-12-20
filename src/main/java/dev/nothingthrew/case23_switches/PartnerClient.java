package dev.nothingthrew.case23_switches;

import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

@Service
public class PartnerClient {

    private final FlakyPartner partner;

    PartnerClient(FlakyPartner partner) {
        this.partner = partner;
    }

    @Retryable(maxRetries = 3, delay = 10)   // up to 4 calls, 10 ms apart
    public String status() {
        return partner.status();
    }
}
