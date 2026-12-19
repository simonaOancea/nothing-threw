package dev.nothingthrew.case1_selfinvocation;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DelegatingOrderService {

    private final OrderRepository orders;
    private final AuditService auditService;

    DelegatingOrderService(OrderRepository orders, AuditService auditService) {
        this.orders = orders;
        this.auditService = auditService;
    }

    @Transactional
    public void placeOrder(String customer, int total) {
        auditService.audit("order attempt by " + customer);   // another bean: the call passes its proxy
        orders.save(new Order(customer, total));
        if (total > SelfCallingOrderService.LIMIT) {
            throw new IllegalArgumentException("over the limit");
        }
    }
}
