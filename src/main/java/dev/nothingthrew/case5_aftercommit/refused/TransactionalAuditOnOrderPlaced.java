package dev.nothingthrew.case5_aftercommit.refused;

import dev.nothingthrew.case5_aftercommit.broken.OrderService.OrderPlaced;
import dev.nothingthrew.domain.AuditEntry;
import dev.nothingthrew.domain.AuditLog;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

// Deliberately not a @Component. The test adds it to the application to see whether Spring accepts it.
public class TransactionalAuditOnOrderPlaced {

    private final AuditLog auditLog;

    public TransactionalAuditOnOrderPlaced(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @Transactional   // default propagation, directly on the listener method
    @TransactionalEventListener
    public void on(OrderPlaced event) {
        auditLog.save(new AuditEntry("order " + event.orderId() + " placed"));
    }
}
