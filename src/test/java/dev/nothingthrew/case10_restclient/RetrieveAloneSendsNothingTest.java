package dev.nothingthrew.case10_restclient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.ServerSocket;
import java.net.URI;

import dev.nothingthrew.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

// Real HTTP: the notifier calls the partner endpoint of this same application on a random port.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
class RetrieveAloneSendsNothingTest {

    @LocalServerPort
    int port;

    @Autowired
    ShipmentNotifier notifier;

    @Autowired
    PartnerSystem partner;

    @BeforeEach
    void forget() {
        partner.clear();
    }

    @Test
    void chainThatStopsAtRetrieveNeverSendsTheRequest() {
        notifier.notifyShipped(partnerUrl("/case10/partner/shipments"), 42);   // nothing throws

        assertThat(partner.received()).isEmpty();
    }

    @Test
    void sameChainWithATerminalOperationSendsIt() {
        notifier.notifyShippedAndReadTheStatus(partnerUrl("/case10/partner/shipments"), 42);

        assertThat(partner.received()).containsExactly(42L);
    }

    // No request means no failure either: a partner that answers 500 goes unnoticed.
    @Test
    void chainThatStopsAtRetrieveDoesNotNoticeAPartnerThatAnswers500() {
        notifier.notifyShipped(partnerUrl("/case10/partner/broken"), 42);   // nothing throws
    }

    @Test
    void withATerminalOperationAPartnerThatAnswers500Throws() {
        assertThatThrownBy(() -> notifier.notifyShippedAndReadTheStatus(partnerUrl("/case10/partner/broken"), 42))
                .isInstanceOf(HttpServerErrorException.class);
    }

    // Not even a connection is attempted: an address where nothing listens raises no error.
    @Test
    void chainThatStopsAtRetrieveDoesNotNoticeAPartnerThatIsNotThere() throws Exception {
        URI nobodyListens = URI.create("http://localhost:" + freePort() + "/shipments");

        notifier.notifyShipped(nobodyListens, 42);   // nothing throws

        assertThatThrownBy(() -> notifier.notifyShippedAndReadTheStatus(nobodyListens, 42))
                .isInstanceOf(ResourceAccessException.class);
    }

    private URI partnerUrl(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static int freePort() throws Exception {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
