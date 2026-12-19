package dev.nothingthrew.case5_aftercommit.flushed;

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

    @Transactional
    public void record(String message) {
        auditLog.saveAndFlush(new AuditEntry(message));   // an attempt to make the lost write loud
    }
}
