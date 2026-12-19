package dev.nothingthrew.case5_aftercommit.flushed;

import dev.nothingthrew.case5_aftercommit.flushed.OrderService.OrderPlaced;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AuditOnOrderPlaced {

    private final AuditService auditService;

    public AuditOnOrderPlaced(AuditService auditService) {
        this.auditService = auditService;
    }

    @TransactionalEventListener   // default phase: AFTER_COMMIT
    public void on(OrderPlaced event) {
        auditService.record("order " + event.orderId() + " placed");
    }
}
