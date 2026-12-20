package dev.nothingthrew.case22_caching;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "prices")
public class Price {

    @Id
    private String sku;

    @Version
    private Long version;

    private int amount;

    protected Price() {
    }

    public Price(String sku, int amount) {
        this.sku = sku;
        this.amount = amount;
    }

    public void changeTo(int newAmount) {
        this.amount = newAmount;
    }

    public String getSku() {
        return sku;
    }

    public int getAmount() {
        return amount;
    }
}
