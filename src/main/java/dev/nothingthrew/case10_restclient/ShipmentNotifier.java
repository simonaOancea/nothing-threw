package dev.nothingthrew.case10_restclient;

import java.net.URI;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class ShipmentNotifier {

    public record Shipped(long orderId) {
    }

    private final RestClient partner = RestClient.create();

    // Fire and forget: nobody needs the response, so the chain stops at retrieve().
    public void notifyShipped(URI partnerUrl, long orderId) {
        partner
                .post()
                .uri(partnerUrl)
                .body(new Shipped(orderId))
                .retrieve();
    }

    // The fix: one more call. A terminal operation is what sends the request.
    public void notifyShippedAndReadTheStatus(URI partnerUrl, long orderId) {
        partner
                .post()
                .uri(partnerUrl)
                .body(new Shipped(orderId))
                .retrieve()
                .toBodilessEntity();
    }
}
