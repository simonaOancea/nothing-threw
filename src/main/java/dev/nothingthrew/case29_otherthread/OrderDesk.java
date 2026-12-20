package dev.nothingthrew.case29_otherthread;

import java.util.List;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderDesk {

    public record OrderPlaced(long orderId) {
    }

    private final OrderRepository orders;
    private final Confirmations confirmations;
    private final ApplicationEventPublisher events;

    OrderDesk(OrderRepository orders, Confirmations confirmations, ApplicationEventPublisher events) {
        this.orders = orders;
        this.confirmations = confirmations;
        this.events = events;
    }

    @Transactional
    public Order placeOrder(String customer, int total) throws InterruptedException {
        Order order = orders.saveAndFlush(new Order(customer, total));
        confirmations.sendFor(order.getId());   // @Async: starts now, on another thread
        Thread.sleep(300);                      // the rest of the work in this transaction
        return order;
    }

    // The fix: hand over after the commit.
    @Transactional
    public Order placeOrderAndConfirmAfterCommit(String customer, int total) throws InterruptedException {
        Order order = orders.saveAndFlush(new Order(customer, total));
        events.publishEvent(new OrderPlaced(order.getId()));
        Thread.sleep(300);
        return order;
    }

    // All or nothing, or so the annotation says. The saves run on the threads of the parallel stream.
    @Transactional
    public void importOrders(List<Integer> totals) {
        totals
                .parallelStream()
                .forEach(total -> orders.save(new Order("import", total)));
        if (totals.contains(0)) {
            throw new IllegalArgumentException("an order cannot have a total of 0");
        }
    }

    // The same with a plain loop on the caller's thread.
    @Transactional
    public void importOrdersOneByOne(List<Integer> totals) {
        totals.forEach(total -> orders.save(new Order("import", total)));
        if (totals.contains(0)) {
            throw new IllegalArgumentException("an order cannot have a total of 0");
        }
    }
}
