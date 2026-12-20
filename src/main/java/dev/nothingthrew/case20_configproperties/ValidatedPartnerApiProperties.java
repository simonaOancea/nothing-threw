package dev.nothingthrew.case20_configproperties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated   // the one line that makes Spring Boot check the constraints at startup
@ConfigurationProperties("partner-api")
public record ValidatedPartnerApiProperties(@NotBlank String apiKey, @DefaultValue("3") @Min(1) int maxAttempts) {
}
