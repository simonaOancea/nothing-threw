package dev.nothingthrew.case25_copyproperties;

// What the service works with.
public class CustomerDraft {

    private String name;
    private String email;
    private int visits;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public int getVisits() {
        return visits;
    }

    public void setVisits(int visits) {
        this.visits = visits;
    }
}
