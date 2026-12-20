package dev.nothingthrew.case18_checkedexception;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(rollbackFor = Exception.class)   // the rule for the whole class
public class CheckoutWithClassLevelRule {

    private final OrderRepository orders;
    private final PaymentGateway payments;

    CheckoutWithClassLevelRule(OrderRepository orders, PaymentGateway payments) {
        this.orders = orders;
        this.payments = payments;
    }

    public Order checkout(String customer, int total) throws PaymentDeclinedException {
        Order order = orders.save(new Order(customer, total));
        payments.charge(customer, total);
        return order;
    }

    @Transactional(timeout = 30)   // added later for the timeout. It replaces the class-level annotation as a whole.
    public Order checkoutWithTimeout(String customer, int total) throws PaymentDeclinedException {
        Order order = orders.save(new Order(customer, total));
        payments.charge(customer, total);
        return order;
    }
}
