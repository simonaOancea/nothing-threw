package dev.nothingthrew.case21_json;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import dev.nothingthrew.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

// The same calls with spring.jackson.use-jackson2-defaults=true, the switch Spring Boot offers
// to applications that come from Jackson 2 (Spring Boot 3).
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.jackson.use-jackson2-defaults=true")
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
class Jackson2DefaultsJsonBindingTest extends PreferencesOverHttp {

    @Test
    void primitiveFieldTheClientLeftOutIsStoredAsFalse() throws Exception {
        HttpResponse<String> response = put("{\"dailyLimit\":20}");   // says nothing about email

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(row())
                .containsEntry("email_enabled", false)   // was true
                .containsEntry("daily_limit", 20);
    }

    @Test
    void misspelledPrimitiveFieldIsDroppedAndTheRealOneIsStoredAsZero() throws Exception {
        HttpResponse<String> response = put("{\"emailEnabled\":true,\"dailyLimt\":20}");   // "Limt"

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(row())
                .containsEntry("email_enabled", true)
                .containsEntry("daily_limit", 0);   // was 50, and the client asked for 20
    }
}
