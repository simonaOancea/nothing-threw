package dev.nothingthrew.case16_bulkupdate;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckIn {

    private final CustomerRepository customers;
    private final VisitCounters counters;

    CheckIn(CustomerRepository customers, VisitCounters counters) {
        this.customers = customers;
        this.counters = counters;
    }

    @Transactional
    public Customer checkIn(long id) {
        customers.findById(id);            // someone looked at the customer earlier in this transaction
        counters.recordVisit(id);          // the database now says visits = 1
        return customers
                .findById(id)              // answered from memory: visits = 0
                .orElseThrow();
    }

    @Transactional
    public Customer checkInAs(long id, String displayName) {
        Customer customer = customers
                .findById(id)
                .orElseThrow();            // visits = 0, held in memory
        counters.recordVisit(id);          // the database now says visits = 1
        customer.rename(displayName);      // at commit Hibernate writes every column of this customer, visits = 0 too
        return customer;
    }

    // The switch from the Spring Data reference: clear the persistence context after the update.
    @Transactional
    public Customer checkInAsWithClearAutomatically(long id, String displayName) {
        Customer customer = customers
                .findById(id)
                .orElseThrow();
        counters.recordVisitAndClear(id);  // the customer loaded above is now detached
        customer.rename(displayName);      // a change to an object Hibernate no longer tracks
        return customer;
    }

    // The fix: update first, load after.
    @Transactional
    public Customer checkInAsUpdatingFirst(long id, String displayName) {
        counters.recordVisit(id);
        Customer customer = customers
                .findById(id)
                .orElseThrow();
        customer.rename(displayName);
        return customer;
    }
}
