package dev.nothingthrew.case19_validation;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// No @Validated on this class either. Spring MVC checks constraints on controller method parameters by itself.
@RestController
class SignupController {

    private final Signups signups;

    SignupController(Signups signups) {
        this.signups = signups;
    }

    @PostMapping("/case19/signups")
    long signUp(@Valid @RequestBody SignupRequest request) {
        return signups
                .signUp(request)
                .getId();
    }

    // A whole list at once. Whether its elements are checked was a lead of its own.
    @PostMapping("/case19/signups/batch")
    int signUpAll(@Valid @RequestBody List<SignupRequest> requests) {
        requests.forEach(signups::signUp);
        return requests.size();
    }

    @GetMapping("/case19/signups/email-check")
    String checkEmail(@RequestParam @Email String email) {
        return "looks fine";
    }
}
