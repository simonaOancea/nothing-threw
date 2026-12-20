package dev.nothingthrew.case19_validation;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;

@Service
public class Signups {

    private final CustomerRepository customers;

    Signups(CustomerRepository customers) {
        this.customers = customers;
    }

    // @Valid is written here "to be safe". On a service without @Validated nothing reads it.
    public Customer signUp(@Valid SignupRequest request) {
        return customers.save(new Customer(request.name(), request.email()));
    }
}
