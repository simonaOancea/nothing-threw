package dev.nothingthrew.case3_readonlycaller;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerProfileService {

    public record CustomerProfile(String name, int visits) {
    }

    private final CustomerRepository customers;
    private final VisitCounter visitCounter;

    CustomerProfileService(CustomerRepository customers, VisitCounter visitCounter) {
        this.customers = customers;
        this.visitCounter = visitCounter;
    }

    @Transactional(readOnly = true)
    public CustomerProfile showProfile(long customerId) {
        visitCounter.recordVisit(customerId);   // @Transactional, wants to write
        Customer customer = customers
                .findById(customerId)
                .orElseThrow();
        return new CustomerProfile(customer.getName(), customer.getVisits());
    }

    @Transactional(readOnly = true)
    public CustomerProfile showProfileCountingWithJdbc(long customerId) {
        visitCounter.recordVisitWithJdbc(customerId);
        Customer customer = customers
                .findById(customerId)
                .orElseThrow();
        return new CustomerProfile(customer.getName(), customer.getVisits());
    }
}
