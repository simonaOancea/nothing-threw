package dev.nothingthrew.case20_configproperties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// ignoreUnknownFields = false: a key under "partner-api" that matches no field stops the startup.
@ConfigurationProperties(prefix = "partner-api", ignoreUnknownFields = false)
public record StrictPartnerApiProperties(String apiKey, @DefaultValue("3") int maxAttempts) {
}
