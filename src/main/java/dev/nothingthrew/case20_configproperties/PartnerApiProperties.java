package dev.nothingthrew.case20_configproperties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// Constraint annotations, but no @Validated on the class.
@ConfigurationProperties("partner-api")
public record PartnerApiProperties(@NotBlank String apiKey, @DefaultValue("3") @Min(1) int maxAttempts) {
}
