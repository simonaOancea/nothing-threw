package dev.nothingthrew.case5_aftercommit.fixed;

import dev.nothingthrew.domain.AuditEntry;
import dev.nothingthrew.domain.AuditLog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLog auditLog;

    AuditService(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)   // the fix: a transaction of its own
    public void record(String message) {
        auditLog.save(new AuditEntry(message));
    }
}
