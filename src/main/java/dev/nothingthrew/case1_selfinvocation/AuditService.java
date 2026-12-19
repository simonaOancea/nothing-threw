package dev.nothingthrew.case1_selfinvocation;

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

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void audit(String message) {
        auditLog.save(new AuditEntry(message));
    }
}
