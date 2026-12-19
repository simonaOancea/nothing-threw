package dev.nothingthrew.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class Order {

    // SEQUENCE with Hibernate's default pool: one database call per 50 ids.
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    private String customer;

    private int total;

    protected Order() {
    }

    public Order(String customer, int total) {
        this.customer = customer;
        this.total = total;
    }

    public Long getId() {
        return id;
    }

    public String getCustomer() {
        return customer;
    }

    public int getTotal() {
        return total;
    }
}
