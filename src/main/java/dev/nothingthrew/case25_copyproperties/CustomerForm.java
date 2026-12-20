package dev.nothingthrew.case25_copyproperties;

// What the web layer receives. Someone renamed "email" to "emailAddress" here, and only here.
public class CustomerForm {

    private String name;
    private String emailAddress;
    private String visits;

    public CustomerForm(String name, String emailAddress, String visits) {
        this.name = name;
        this.emailAddress = emailAddress;
        this.visits = visits;
    }

    public String getName() {
        return name;
    }

    public String getEmailAddress() {
        return emailAddress;
    }

    public String getVisits() {
        return visits;
    }
}
