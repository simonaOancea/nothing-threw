package dev.nothingthrew.case7_rollbacktests;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SignupService {

    private final CustomerRepository customers;

    SignupService(CustomerRepository customers) {
        this.customers = customers;
    }

    // customers.email has a unique constraint. Hibernate sends the INSERT at flush time, normally at commit.
    @Transactional
    public Customer signUp(String name, String email) {
        return customers.save(new Customer(name, email));
    }
}
