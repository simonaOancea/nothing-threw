package dev.nothingthrew.case18_checkedexception;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Checkout {

    private final OrderRepository orders;
    private final PaymentGateway payments;

    Checkout(OrderRepository orders, PaymentGateway payments) {
        this.orders = orders;
        this.payments = payments;
    }

    @Transactional
    public Order checkout(String customer, int total) throws PaymentDeclinedException {
        Order order = orders.save(new Order(customer, total));
        payments.charge(customer, total);   // may throw PaymentDeclinedException, a checked exception
        return order;
    }

    // The fix on one method.
    @Transactional(rollbackFor = Exception.class)
    public Order checkoutRollingBackOnAnyException(String customer, int total) throws PaymentDeclinedException {
        Order order = orders.save(new Order(customer, total));
        payments.charge(customer, total);
        return order;
    }
}
