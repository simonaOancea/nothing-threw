package dev.nothingthrew.case20_configproperties;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

// Small contexts without a database: Spring Boot's own property binding and validation, nothing else.
class ConfigurationPropertiesTest {

    @EnableConfigurationProperties(PartnerApiProperties.class)
    static class Lenient {
    }

    @EnableConfigurationProperties(StrictPartnerApiProperties.class)
    static class Strict {
    }

    @EnableConfigurationProperties(ValidatedPartnerApiProperties.class)
    static class Validated {
    }

    ApplicationContextRunner application = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ConfigurationPropertiesAutoConfiguration.class,
                    ValidationAutoConfiguration.class));

    @Test
    void correctlySpelledKeyIsUsed() {
        application
                .withUserConfiguration(Lenient.class)
                .withPropertyValues("partner-api.api-key=secret", "partner-api.max-attempts=10")
                .run(context -> assertThat(context.getBean(PartnerApiProperties.class).maxAttempts()).isEqualTo(10));
    }

    @Test
    void misspelledKeyIsIgnoredAndTheDefaultIsUsed() {
        application
                .withUserConfiguration(Lenient.class)
                .withPropertyValues("partner-api.api-key=secret", "partner-api.max-atempts=10")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(PartnerApiProperties.class).maxAttempts()).isEqualTo(3);
                });
    }

    @Test
    void withIgnoreUnknownFieldsFalseTheMisspelledKeyStopsTheStartup() {
        application
                .withUserConfiguration(Strict.class)
                .withPropertyValues("partner-api.api-key=secret", "partner-api.max-atempts=10")
                .run(context -> assertThat(context)
                        .getFailure()
                        .rootCause()
                        .hasMessageContaining("The elements [partner-api.max-atempts] were left unbound"));
    }

    @Test
    void constraintAnnotationsWithoutValidatedAreNotChecked() {
        application
                .withUserConfiguration(Lenient.class)
                .withPropertyValues("partner-api.max-attempts=0")   // and no api-key at all
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    PartnerApiProperties properties = context.getBean(PartnerApiProperties.class);
                    assertThat(properties.apiKey()).isNull();          // @NotBlank
                    assertThat(properties.maxAttempts()).isZero();     // @Min(1)
                });
    }

    @Test
    void withValidatedTheSameValuesStopTheStartup() {
        application
                .withUserConfiguration(Validated.class)
                .withPropertyValues("partner-api.max-attempts=0")
                .run(context -> assertThat(context)
                        .getFailure()
                        .rootCause()
                        .hasMessageContaining("apiKey")
                        .hasMessageContaining("maxAttempts"));
    }
}
