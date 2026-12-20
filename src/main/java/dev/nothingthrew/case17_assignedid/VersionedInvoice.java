package dev.nothingthrew.case17_assignedid;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

// The same invoice with a @Version field. While it is null, Spring Data treats the entity as new.
@Entity
@Table(name = "versioned_invoices")
public class VersionedInvoice {

    @Id
    private UUID id;

    @Version
    private Long version;

    private String customer;

    private String status = "DRAFT";

    protected VersionedInvoice() {
    }

    public VersionedInvoice(UUID id, String customer) {
        this.id = id;
        this.customer = customer;
    }

    public void markSent() {
        this.status = "SENT";
    }

    public UUID getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }
}
