package dev.nothingthrew.case21_json;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

// The same calls with spring.jackson.deserialization.fail-on-unknown-properties=true.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.jackson.deserialization.fail-on-unknown-properties=true")
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
class StrictJsonBindingTest extends PreferencesOverHttp {

    @Test
    void misspelledFieldInAPatchIsRejectedWith400() throws Exception {
        assertThat(patch("{\"dailyLimt\":20}").statusCode()).isEqualTo(400);
        assertThat(row()).containsEntry("daily_limit", 50);
    }

    @Test
    void correctlySpelledPatchStillChangesTheLimit() throws Exception {
        assertThat(patch("{\"dailyLimit\":20}").statusCode()).isEqualTo(200);
        assertThat(row()).containsEntry("daily_limit", 20);
    }
}
