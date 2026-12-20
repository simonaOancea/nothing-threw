package dev.nothingthrew.case17_assignedid;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "invoices")
public class Invoice {

    // No @GeneratedValue: the application picks the id.
    @Id
    private UUID id;

    private String customer;

    private String status = "DRAFT";

    protected Invoice() {
    }

    public Invoice(UUID id, String customer) {
        this.id = id;
        this.customer = customer;
    }

    public void markSent() {
        this.status = "SENT";
    }

    public UUID getId() {
        return id;
    }

    public String getCustomer() {
        return customer;
    }

    public String getStatus() {
        return status;
    }
}
