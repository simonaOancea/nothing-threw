package dev.nothingthrew.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

@Entity
@Table(name = "customers")
public class Customer {

    // SEQUENCE, one database call per id (allocationSize = 1).
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "customer_id")
    @SequenceGenerator(name = "customer_id", sequenceName = "customer_id_seq", allocationSize = 1)
    private Long id;

    private String name;

    @Column(unique = true)
    private String email;

    private int visits;

    protected Customer() {
    }

    public Customer(String name) {
        this(name, null);
    }

    public Customer(String name, String email) {
        this.name = name;
        this.email = email;
    }

    public void rename(String newName) {
        this.name = newName;
    }

    public void recordVisit() {
        this.visits++;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public int getVisits() {
        return visits;
    }
}
