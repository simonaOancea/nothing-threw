package dev.nothingthrew.case4_readonlywrite;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import dev.nothingthrew.TestcontainersConfiguration;
import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

// Real HTTP calls against the application on a random port. spring.jpa.open-in-view is left at its default (on).
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
class ReadOnlyWriteOverHttpTest {

    @LocalServerPort
    int port;

    @Autowired
    CustomerRepository customers;

    @Autowired
    JdbcTemplate jdbc;

    long ada;

    @BeforeEach
    void oneCustomer() {
        ada = customers
                .save(new Customer("Ada"))
                .getId();
    }

    @Test
    void renameEndpointAnswers200WithTheNewNameWhileTheRowKeepsTheOldOne() throws Exception {
        HttpResponse<String> response = put("/customers/" + ada + "/name?value=Grace");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"id\":" + ada + ",\"name\":\"Grace\"}");
        assertThat(nameInDatabase()).isEqualTo("Ada");
    }

    // The same explicit flush that is silent in ReadOnlyWriteTest. Behind a web request it fails.
    @Test
    void withOpenInViewAnExplicitFlushIsRejectedByPostgresAndTheEndpointAnswers500() throws Exception {
        HttpResponse<String> response = put("/customers/" + ada + "/name-with-flush?value=Grace");

        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(nameInDatabase()).isEqualTo("Ada");
    }

    private HttpResponse<String> put(String path) throws Exception {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + path))
                .PUT(HttpRequest.BodyPublishers.noBody())
                .build();
        return HttpClient
                .newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String nameInDatabase() {
        return jdbc.queryForObject("select name from customers where id = ?", String.class, ada);
    }
}
