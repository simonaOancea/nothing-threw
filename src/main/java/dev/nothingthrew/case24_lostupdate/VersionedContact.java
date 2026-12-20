package dev.nothingthrew.case24_lostupdate;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

// The same with a @Version field: Hibernate adds "and version = ?" to the UPDATE.
@Entity
@Table(name = "versioned_contacts")
public class VersionedContact extends ContactDetails {

    @Version
    private Long version;

    protected VersionedContact() {
    }

    public VersionedContact(String email, String phone) {
        super(email, phone);
    }
}
