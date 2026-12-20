package dev.nothingthrew.case21_json;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import dev.nothingthrew.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

// Spring Boot 4's default JSON settings (Jackson 3).
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
class JsonBindingTest extends PreferencesOverHttp {

    @Test
    void misspelledFieldInAPatchIsDroppedAndTheEndpointAnswers200WhileNothingChanges() throws Exception {
        HttpResponse<String> response = patch("{\"dailyLimt\":20}");   // "Limt"

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(row())
                .containsEntry("email_enabled", true)
                .containsEntry("daily_limit", 50);   // the client asked for 20
    }

    @Test
    void correctlySpelledPatchChangesTheLimit() throws Exception {
        assertThat(patch("{\"dailyLimit\":20}").statusCode()).isEqualTo(200);
        assertThat(row())
                .containsEntry("email_enabled", true)
                .containsEntry("daily_limit", 20);
    }

    // The lead said: a missing boolean silently becomes false. On Jackson 3 it does not.
    @Test
    void primitiveFieldTheClientLeftOutIsRejectedWith400() throws Exception {
        HttpResponse<String> response = put("{\"dailyLimit\":20}");   // says nothing about email

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(row())
                .containsEntry("email_enabled", true)
                .containsEntry("daily_limit", 50);
    }

    // A misspelled primitive field is caught the same way: the real field is then missing.
    @Test
    void misspelledPrimitiveFieldIsRejectedWith400() throws Exception {
        HttpResponse<String> response = put("{\"emailEnabled\":true,\"dailyLimt\":20}");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(row()).containsEntry("daily_limit", 50);
    }

    @Test
    void completePutIsStored() throws Exception {
        assertThat(put("{\"emailEnabled\":false,\"dailyLimit\":20}").statusCode()).isEqualTo(200);
        assertThat(row())
                .containsEntry("email_enabled", false)
                .containsEntry("daily_limit", 20);
    }
}
