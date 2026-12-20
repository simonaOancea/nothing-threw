package dev.nothingthrew.case19_validation;

import dev.nothingthrew.domain.Customer;
import org.springframework.stereotype.Component;

// A second way in, added later: a file import. It calls the same service, without the controller in front.
@Component
public class SignupImport {

    private final Signups signups;

    SignupImport(Signups signups) {
        this.signups = signups;
    }

    public Customer importLine(String line) {
        String[] fields = line.split(";", -1);
        return signups.signUp(new SignupRequest(fields[0], fields[1]));
    }
}
