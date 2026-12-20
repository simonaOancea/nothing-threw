package dev.nothingthrew.case15_openinview;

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
class OpenInViewOverHttpTest {

    @LocalServerPort
    int port;

    @Autowired
    CustomerRepository customers;

    @Autowired
    CustomerCards cards;

    @Autowired
    JdbcTemplate jdbc;

    long ada;

    @BeforeEach
    void oneCustomer() {
        ada = customers
                .save(new Customer("Ada Lovelace"))
                .getId();
    }

    @Test
    void getRequestThatOnlyShowsACardOverwritesTheNameInTheDatabase() throws Exception {
        HttpResponse<String> response = get("/case15/customers/" + ada + "/card");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"id\":" + ada + ",\"name\":\"A. L.\"}");
        assertThat(nameInDatabase()).isEqualTo("A. L.");   // nobody called save()
    }

    @Test
    void withoutALaterTransactionTheSameChangeIsNotWritten() throws Exception {
        HttpResponse<String> response = get("/case15/customers/" + ada + "/card-without-access-log");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"id\":" + ada + ",\"name\":\"A. L.\"}");
        assertThat(nameInDatabase()).isEqualTo("Ada Lovelace");
    }

    // The same bean method called without a web request around it, as a scheduled job or a message listener would.
    @Test
    void sameMethodCalledOutsideAWebRequestLeavesTheNameAlone() {
        CustomerCards.Card card = cards.cardFor(ada);

        assertThat(card.name()).isEqualTo("A. L.");
        assertThat(nameInDatabase()).isEqualTo("Ada Lovelace");
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + path))
                .GET()
                .build();
        return HttpClient
                .newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String nameInDatabase() {
        return jdbc.queryForObject("select name from customers where id = ?", String.class, ada);
    }
}
