package dev.nothingthrew.case24_lostupdate;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

// Shared fields of the three variants in this case: Contact, VersionedContact, DynamicUpdateContact.
@MappedSuperclass
public abstract class ContactDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String email;

    private String phone;

    protected ContactDetails() {
    }

    protected ContactDetails(String email, String phone) {
        this.email = email;
        this.phone = phone;
    }

    public void changeEmail(String email) {
        this.email = email;
    }

    public void changePhone(String phone) {
        this.phone = phone;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }
}
