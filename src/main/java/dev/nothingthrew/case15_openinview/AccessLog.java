package dev.nothingthrew.case15_openinview;

import dev.nothingthrew.domain.AuditEntry;
import dev.nothingthrew.domain.AuditLog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccessLog {

    private final AuditLog auditLog;

    AccessLog(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @Transactional
    public void record(String message) {
        auditLog.save(new AuditEntry(message));
    }
}
