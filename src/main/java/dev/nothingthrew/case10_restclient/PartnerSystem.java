package dev.nothingthrew.case10_restclient;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import dev.nothingthrew.case10_restclient.ShipmentNotifier.Shipped;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Stands in for the partner's system: an HTTP endpoint that remembers what it received. */
@RestController
public class PartnerSystem {

    private final List<Long> received = new CopyOnWriteArrayList<>();

    @PostMapping("/case10/partner/shipments")
    void shipped(@RequestBody Shipped shipped) {
        received.add(shipped.orderId());
    }

    @PostMapping("/case10/partner/broken")
    ResponseEntity<Void> alwaysFails() {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .build();
    }

    public List<Long> received() {
        return List.copyOf(received);
    }

    public void clear() {
        received.clear();
    }
}
