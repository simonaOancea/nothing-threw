package dev.nothingthrew.case11_async;

import org.springframework.stereotype.Service;

@Service
public class Registration {

    private final WelcomeMailer mailer;

    Registration(WelcomeMailer mailer) {
        this.mailer = mailer;
    }

    public String register(String email) {
        mailer.send(email);
        return "registered " + email;
    }

    // The same, after someone changed the mailer to return a Future. Nobody reads it here.
    public String registerWithTheMailerThatReturnsAFuture(String email) {
        mailer.sendAndReport(email);
        return "registered " + email;
    }
}
