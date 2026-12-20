package dev.nothingthrew.case15_openinview;

import java.util.Arrays;
import java.util.stream.Collectors;

import dev.nothingthrew.domain.Customer;
import org.springframework.stereotype.Service;

@Service
public class CustomerCards {

    public record Card(long id, String name) {
    }

    private final CustomerLookup lookup;
    private final AccessLog accessLog;

    CustomerCards(CustomerLookup lookup, AccessLog accessLog) {
        this.lookup = lookup;
        this.accessLog = accessLog;
    }

    // No @Transactional here. Nothing in this method saves the customer.
    public Card cardFor(long id) {
        Customer customer = lookup.find(id);                    // transaction 1, read-only, ends here
        customer.rename(initials(customer.getName()));          // "Ada Lovelace" becomes "A. L.", only for the card
        accessLog.record("card shown for customer " + id);      // transaction 2, about something else
        return new Card(customer.getId(), customer.getName());
    }

    // The same without the second transaction.
    public Card cardWithoutAccessLogFor(long id) {
        Customer customer = lookup.find(id);
        customer.rename(initials(customer.getName()));
        return new Card(customer.getId(), customer.getName());
    }

    private static String initials(String name) {
        return Arrays
                .stream(name.split(" "))
                .map(part -> part.charAt(0) + ".")
                .collect(Collectors.joining(" "));
    }
}
