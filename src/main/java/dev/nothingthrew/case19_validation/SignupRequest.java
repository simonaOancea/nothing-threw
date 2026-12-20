package dev.nothingthrew.case19_validation;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SignupRequest(@NotBlank String name, @NotBlank @Email String email) {
}
