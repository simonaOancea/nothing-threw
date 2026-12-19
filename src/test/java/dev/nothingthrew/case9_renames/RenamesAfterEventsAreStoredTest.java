package dev.nothingthrew.case9_renames;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.nothingthrew.ModulithTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;

/**
 * A rename cannot be replayed inside one code base. So each test inserts the row that the previous version of
 * the code would have left behind in event_publication, and then lets today's code resubmit it.
 */
@ModulithTest
@ExtendWith(OutputCaptureExtension.class)
class RenamesAfterEventsAreStoredTest {

    static final String EVENT_TYPE = "dev.nothingthrew.case9_renames.Shipping$OrderShipped";
    static final String LISTENER_ID = "dev.nothingthrew.case9_renames.NotifyCustomer.on(" + EVENT_TYPE + ")";

    @Autowired
    Shipping shipping;

    @Autowired
    SentNotifications notifications;

    @Autowired
    FailedEventPublications failedPublications;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        notifications.clear();
        jdbc.update("delete from event_publication");
    }

    // What a stored publication holds: the listener's method signature, the event's class name, the event as JSON.
    @Test
    void storedPublicationNamesTheListenerMethodAndTheEventClassAndTheEventFields() {
        shipping.ship(7, "TRK-7");

        awaitNotifications(2);
        Map<String, Object> row = jdbc.queryForMap(
                "select listener_id, event_type, serialized_event from event_publication where listener_id like '%NotifyCustomer%'");
        assertThat(row)
                .containsEntry("listener_id", LISTENER_ID)
                .containsEntry("event_type", EVENT_TYPE)
                .containsEntry("serialized_event", "{\"orderId\":7,\"trackingCode\":\"TRK-7\"}");
    }

    @Test
    void renamedEventFieldArrivesAsNullAndThePublicationIsMarkedCompleted() {
        storeFailedPublication(LISTENER_ID, EVENT_TYPE, "{\"orderId\":7,\"trackingNumber\":\"TRK-7\"}");

        failedPublications.resubmit(ResubmissionOptions.defaults());   // nothing throws

        await()
                .untilAsserted(() -> assertThat(statuses()).containsExactly("COMPLETED"));
        assertThat(notifications.all()).containsExactly("Order 7 shipped, tracking code null");
    }

    @Test
    void renamedListenerMethodIsOnlyLoggedAndThePublicationStaysFailedForever(CapturedOutput output) {
        String idBeforeTheRename = LISTENER_ID.replace(".on(", ".onOrderShipped(");
        storeFailedPublication(idBeforeTheRename, EVENT_TYPE, "{\"orderId\":7,\"trackingCode\":\"TRK-7\"}");

        failedPublications.resubmit(ResubmissionOptions.defaults());   // nothing throws
        failedPublications.resubmit(ResubmissionOptions.defaults());

        assertThat(statuses()).containsExactly("FAILED");
        assertThat(notifications.all()).isEmpty();
        assertThat(output)
                .containsPattern("ERROR .* Listener .*NotifyCustomer.onOrderShipped.* not found! "
                        + "Skipping invocation and leaving event publication");
    }

    @Test
    void renamedEventClassMakesResubmitThrowAndBlocksTheHealthyPublicationToo() throws InterruptedException {
        storeFailedPublication(LISTENER_ID, EVENT_TYPE, "{\"orderId\":8,\"trackingCode\":\"TRK-8\"}");
        storeFailedPublication(LISTENER_ID, EVENT_TYPE.replace("OrderShipped", "OrderDispatched"),
                "{\"orderId\":9,\"trackingCode\":\"TRK-9\"}");

        assertThatThrownBy(() -> failedPublications.resubmit(ResubmissionOptions.defaults()))
                .hasMessageContaining("Unable to locate named class dev.nothingthrew.case9_renames.Shipping$OrderDispatched");

        Thread.sleep(1_000);
        assertThat(statuses()).containsExactly("FAILED", "FAILED");
        assertThat(notifications.all()).isEmpty();   // order 8 was fine, and was not resubmitted either
    }

    @Test
    void listenerWithAnIdOfItsOwnIsStoredUnderThatId() {
        shipping.ship(7, "TRK-7");

        awaitNotifications(2);
        assertThat(jdbc.queryForList("select listener_id from event_publication", String.class))
                .contains("notify-courier-on-order-shipped");
    }

    private void awaitNotifications(int expected) {
        await()
                .untilAsserted(() -> assertThat(notifications.all()).hasSize(expected));
    }

    private void storeFailedPublication(String listenerId, String eventType, String json) {
        jdbc.update(
                "insert into event_publication "
                        + "(id, listener_id, event_type, serialized_event, publication_date, status, completion_attempts) "
                        + "values (?, ?, ?, ?, now() - interval '1 hour', 'FAILED', 1)",
                UUID.randomUUID(), listenerId, eventType, json);
    }

    private List<String> statuses() {
        return jdbc.queryForList("select status from event_publication order by publication_date, id", String.class);
    }
}
