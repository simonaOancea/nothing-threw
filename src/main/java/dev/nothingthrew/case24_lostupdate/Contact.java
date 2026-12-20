package dev.nothingthrew.case24_lostupdate;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

// A plain entity, as most are: no @Version, no @DynamicUpdate.
@Entity
@Table(name = "contacts")
public class Contact extends ContactDetails {

    protected Contact() {
    }

    public Contact(String email, String phone) {
        super(email, phone);
    }
}
