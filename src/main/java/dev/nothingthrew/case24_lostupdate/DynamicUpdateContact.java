package dev.nothingthrew.case24_lostupdate;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;

// The same with @DynamicUpdate: Hibernate writes only the columns that changed.
@Entity
@DynamicUpdate
@Table(name = "dynamic_update_contacts")
public class DynamicUpdateContact extends ContactDetails {

    protected DynamicUpdateContact() {
    }

    public DynamicUpdateContact(String email, String phone) {
        super(email, phone);
    }
}
