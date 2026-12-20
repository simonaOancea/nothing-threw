package dev.nothingthrew.case25_copyproperties;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

@Service
public class Registrations {

    private final CustomerRepository customers;

    Registrations(CustomerRepository customers) {
        this.customers = customers;
    }

    public Customer register(CustomerForm form) {
        CustomerDraft draft = new CustomerDraft();
        BeanUtils.copyProperties(form, draft);   // copies what matches by name and type, and skips the rest
        return customers.save(new Customer(draft.getName(), draft.getEmail()));
    }
}
