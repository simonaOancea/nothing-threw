package dev.nothingthrew.case21_json;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "preferences")
public class Preferences {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private boolean emailEnabled;

    private int dailyLimit;

    protected Preferences() {
    }

    public Preferences(boolean emailEnabled, int dailyLimit) {
        this.emailEnabled = emailEnabled;
        this.dailyLimit = dailyLimit;
    }

    public void change(boolean emailEnabled, int dailyLimit) {
        this.emailEnabled = emailEnabled;
        this.dailyLimit = dailyLimit;
    }

    public Long getId() {
        return id;
    }

    public boolean isEmailEnabled() {
        return emailEnabled;
    }

    public int getDailyLimit() {
        return dailyLimit;
    }
}
