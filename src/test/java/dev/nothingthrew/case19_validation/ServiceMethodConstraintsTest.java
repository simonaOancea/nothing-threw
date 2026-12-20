package dev.nothingthrew.case19_validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import dev.nothingthrew.TestcontainersConfiguration;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

// The same invalid signup (an empty name, and an email that is not one) through three ways in.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
class ServiceMethodConstraintsTest {

    @LocalServerPort
    int port;

    @Autowired
    SignupImport signupImport;

    @Autowired
    ValidatedSignups validatedSignups;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void noCustomers() {
        jdbc.update("delete from customers");
    }

    @Test
    void controllerRejectsTheInvalidSignupWith400() throws Exception {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + "/case19/signups"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"\",\"email\":\"not-an-email\"}"))
                .build();

        HttpResponse<String> response = send(request);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(storedEmails()).isEmpty();
    }

    // The lead said: the elements of a list body are not checked. On Spring Framework 7.1 they are.
    @Test
    void controllerRejectsAListWithAnInvalidSignupWith400() throws Exception {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + "/case19/signups/batch"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("[{\"name\":\"\",\"email\":\"not-an-email\"}]"))
                .build();

        HttpResponse<String> response = send(request);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(storedEmails()).isEmpty();
    }

    // A constraint directly on a controller parameter is checked too, without @Validated on the controller.
    @Test
    void controllerRejectsAnInvalidRequestParameterWith400() throws Exception {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + "/case19/signups/email-check?email=not-an-email"))
                .GET()
                .build();

        assertThat(send(request).statusCode()).isEqualTo(400);
    }

    @Test
    void sameInvalidSignupThroughTheImportIsSavedBecauseNothingChecksTheServiceMethod() {
        signupImport.importLine(";not-an-email");   // nothing throws

        assertThat(storedEmails()).containsExactly("not-an-email");
    }

    @Test
    void withValidatedOnTheServiceTheInvalidSignupThrows() {
        assertThatThrownBy(() -> validatedSignups.signUp(new SignupRequest("", "not-an-email")))
                .isInstanceOf(ConstraintViolationException.class);

        assertThat(storedEmails()).isEmpty();
    }

    private List<String> storedEmails() {
        return jdbc.queryForList("select email from customers", String.class);
    }

    private static HttpResponse<String> send(HttpRequest request) throws Exception {
        return HttpClient
                .newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());
    }
}
