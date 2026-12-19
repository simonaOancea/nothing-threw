package dev.nothingthrew.case4_readonlywrite;

import dev.nothingthrew.domain.Customer;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CustomerController {

    record CustomerResponse(long id, String name) {
    }

    private final CustomerService customers;

    CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @PutMapping("/customers/{id}/name")
    CustomerResponse rename(@PathVariable long id, @RequestParam String value) {
        Customer renamed = customers.rename(id, value);
        return new CustomerResponse(renamed.getId(), renamed.getName());
    }

    @PutMapping("/customers/{id}/name-with-flush")
    CustomerResponse renameAndFlush(@PathVariable long id, @RequestParam String value) {
        Customer renamed = customers.renameAndFlush(id, value);
        return new CustomerResponse(renamed.getId(), renamed.getName());
    }
}
