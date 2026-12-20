package dev.nothingthrew.leads_dropped;

import dev.nothingthrew.domain.AuditEntry;
import dev.nothingthrew.domain.AuditLog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// For a lead that was checked and dropped: a transaction timeout and slow work that is not SQL.
@Service
public class SlowReport {

    private final AuditLog auditLog;

    SlowReport(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @Transactional(timeout = 1)
    public void buildSlowlyAfterTheLastStatement(String name) throws InterruptedException {
        auditLog.saveAndFlush(new AuditEntry(name));   // the last SQL statement
        Thread.sleep(2_000);                           // two seconds of work that is not SQL
    }

    @Transactional(timeout = 1)
    public void buildSlowlyBeforeTheLastStatement(String name) throws InterruptedException {
        Thread.sleep(2_000);
        auditLog.saveAndFlush(new AuditEntry(name));
    }
}
