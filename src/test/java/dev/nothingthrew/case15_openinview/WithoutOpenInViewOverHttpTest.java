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

// The same HTTP call with spring.jpa.open-in-view=false.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "spring.jpa.open-in-view=false")
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
class WithoutOpenInViewOverHttpTest {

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
                .save(new Customer("Ada Lovelace"))
                .getId();
    }

    @Test
    void withoutOpenInViewTheSameGetRequestLeavesTheNameAlone() throws Exception {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + "/case15/customers/" + ada + "/card"))
                .GET()
                .build();
        HttpResponse<String> response = HttpClient
                .newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"id\":" + ada + ",\"name\":\"A. L.\"}");
        assertThat(jdbc.queryForObject("select name from customers where id = ?", String.class, ada))
                .isEqualTo("Ada Lovelace");
    }
}
