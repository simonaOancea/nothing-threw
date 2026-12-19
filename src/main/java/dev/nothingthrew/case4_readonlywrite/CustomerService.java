package dev.nothingthrew.case4_readonlywrite;

import dev.nothingthrew.domain.AuditEntry;
import dev.nothingthrew.domain.AuditLog;
import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)   // class-level default, written with the finders in mind
public class CustomerService {

    private final CustomerRepository customers;
    private final OrderRepository orders;
    private final AuditLog auditLog;

    CustomerService(CustomerRepository customers, OrderRepository orders, AuditLog auditLog) {
        this.customers = customers;
        this.orders = orders;
        this.auditLog = auditLog;
    }

    public Customer find(long id) {
        return customers
                .findById(id)
                .orElseThrow();
    }

    // No @Transactional of its own, so the class-level readOnly = true applies here too.
    public Customer rename(long id, String newName) {
        Customer customer = find(id);
        customer.rename(newName);
        return customer;
    }

    // The fix: a read-write transaction for the method that writes.
    @Transactional
    public Customer renameInReadWriteTransaction(long id, String newName) {
        Customer customer = find(id);
        customer.rename(newName);
        return customer;
    }

    public Customer renameAndFlush(long id, String newName) {
        Customer customer = find(id);
        customer.rename(newName);
        return customers.saveAndFlush(customer);
    }

    public Customer renameAndSave(long id, String newName) {
        Customer customer = find(id);
        customer.rename(newName);
        return customers.save(customer);
    }

    public AuditEntry audit(String message) {                 // IDENTITY id
        return auditLog.save(new AuditEntry(message));
    }

    public Order placeOrder(String customer, int total) {     // SEQUENCE id, ids handed out from a pool of 50
        return orders.save(new Order(customer, total));
    }

    public Customer register(String name) {                   // SEQUENCE id, one database call per id
        return customers.save(new Customer(name));
    }
}
