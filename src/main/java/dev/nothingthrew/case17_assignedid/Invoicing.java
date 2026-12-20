package dev.nothingthrew.case17_assignedid;

import java.util.UUID;

import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Invoicing {

    private final InvoiceRepository invoices;
    private final VersionedInvoiceRepository versionedInvoices;
    private final CustomerRepository customers;

    Invoicing(InvoiceRepository invoices, VersionedInvoiceRepository versionedInvoices,
            CustomerRepository customers) {
        this.invoices = invoices;
        this.versionedInvoices = versionedInvoices;
        this.customers = customers;
    }

    @Transactional
    public Invoice issue(String customer) {
        Invoice invoice = new Invoice(UUID.randomUUID(), customer);
        invoices.save(invoice);   // the id is set, so Spring Data calls merge(), and merge() returns a managed copy
        invoice.markSent();       // changes the object that was passed in, which Hibernate does not track
        return invoice;
    }

    // The same pattern with a generated id: save() calls persist(), and the object passed in is the managed one.
    @Transactional
    public Customer register(String name) {
        Customer customer = new Customer("to be named");
        customers.save(customer);
        customer.rename(name);
        return customer;
    }

    // Fix 1: keep working with what save() returns.
    @Transactional
    public Invoice issueUsingWhatSaveReturns(String customer) {
        Invoice invoice = invoices.save(new Invoice(UUID.randomUUID(), customer));
        invoice.markSent();
        return invoice;
    }

    // Fix 2: a @Version field on the entity. The code is the same as in issue().
    @Transactional
    public VersionedInvoice issueVersioned(String customer) {
        VersionedInvoice invoice = new VersionedInvoice(UUID.randomUUID(), customer);
        versionedInvoices.save(invoice);
        invoice.markSent();
        return invoice;
    }
}
