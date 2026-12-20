package dev.nothingthrew.case15_openinview;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerLookup {

    private final CustomerRepository customers;

    CustomerLookup(CustomerRepository customers) {
        this.customers = customers;
    }

    @Transactional(readOnly = true)
    public Customer find(long id) {
        return customers
                .findById(id)
                .orElseThrow();
    }
}
