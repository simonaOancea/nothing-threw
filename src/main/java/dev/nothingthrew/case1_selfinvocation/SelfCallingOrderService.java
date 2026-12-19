package dev.nothingthrew.case1_selfinvocation;

import dev.nothingthrew.domain.AuditEntry;
import dev.nothingthrew.domain.AuditLog;
import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SelfCallingOrderService {

    static final int LIMIT = 1_000;

    private final OrderRepository orders;
    private final AuditLog auditLog;

    SelfCallingOrderService(OrderRepository orders, AuditLog auditLog) {
        this.orders = orders;
        this.auditLog = auditLog;
    }

    @Transactional
    public void placeOrder(String customer, int total) {
        audit("order attempt by " + customer);   // a plain call on "this": it never passes the proxy
        orders.save(new Order(customer, total));
        if (total > LIMIT) {
            throw new IllegalArgumentException("over the limit");
        }
    }

    // Meant to survive a rollback of the order.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void audit(String message) {
        auditLog.save(new AuditEntry(message));
    }
}
