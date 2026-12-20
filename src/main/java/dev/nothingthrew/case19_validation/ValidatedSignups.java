package dev.nothingthrew.case19_validation;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Service
@Validated   // the one line that makes Spring check the constraints on this class's methods
public class ValidatedSignups {

    private final CustomerRepository customers;

    ValidatedSignups(CustomerRepository customers) {
        this.customers = customers;
    }

    public Customer signUp(@Valid SignupRequest request) {
        return customers.save(new Customer(request.name(), request.email()));
    }
}
