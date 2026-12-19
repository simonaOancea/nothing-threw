package dev.nothingthrew.case5_aftercommit.broken;

import dev.nothingthrew.domain.AuditEntry;
import dev.nothingthrew.domain.AuditLog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLog auditLog;

    AuditService(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @Transactional   // default propagation: joins the transaction that has just committed
    public void record(String message) {
        auditLog.save(new AuditEntry(message));
    }
}
