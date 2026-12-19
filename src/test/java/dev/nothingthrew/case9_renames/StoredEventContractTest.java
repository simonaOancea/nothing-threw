package dev.nothingthrew.case9_renames;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import dev.nothingthrew.ModulithTest;
import dev.nothingthrew.case9_renames.Shipping.OrderShipped;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationListener;
import org.springframework.context.support.AbstractApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.event.TransactionalApplicationListener;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

// Tests that catch a rename before it meets stored rows in production.
@ModulithTest
class StoredEventContractTest {

    @Autowired
    JsonMapper mapper;   // the mapper Spring Modulith serialises events with

    @Autowired
    AbstractApplicationContext application;

    @Autowired
    JdbcTemplate jdbc;

    // --- Event fields: keep a payload as an older version stored it, and read it strictly ---

    @Test
    void applicationsMapperReadsTheOldPayloadWithoutComplaining() {
        OrderShipped event = mapper.readValue(stored("order-shipped.before-rename.json"), OrderShipped.class);

        assertThat(event.orderId()).isEqualTo(7);
        assertThat(event.trackingCode()).isNull();
    }

    @Test
    void strictReaderRejectsThePayloadStoredBeforeTheRename() {
        JsonMapper strict = strict();

        assertThatThrownBy(() -> strict.readValue(stored("order-shipped.before-rename.json"), OrderShipped.class))
                .isInstanceOf(UnrecognizedPropertyException.class)
                .hasMessageContaining("trackingNumber");
    }

    @Test
    void strictReaderAcceptsThePayloadStoredByTodaysCode() {
        OrderShipped event = strict()
                .readValue(stored("order-shipped.json"), OrderShipped.class);

        assertThat(event).isEqualTo(new OrderShipped(7, "TRK-7"));
    }

    // --- Listener ids: pin them down, and look for stored rows that no listener claims ---

    @Test
    void listenerIdsMatchTheApprovedList() throws IOException {
        List<String> approved = new ClassPathResource("approved-listener-ids.txt")
                .getContentAsString(StandardCharsets.UTF_8)
                .lines()
                .toList();

        assertThat(listenerIds()).containsExactlyInAnyOrderElementsOf(approved);
    }

    @Test
    void storedRowWhoseListenerWasRenamedShowsUpAsAnOrphan() {
        jdbc.update("delete from event_publication");
        String idBeforeTheRename = RenamesAfterEventsAreStoredTest.LISTENER_ID.replace(".on(", ".onOrderShipped(");
        jdbc.update(
                "insert into event_publication "
                        + "(id, listener_id, event_type, serialized_event, publication_date, status, completion_attempts) "
                        + "values (?, ?, ?, ?, now(), 'FAILED', 1)",
                UUID.randomUUID(), idBeforeTheRename, RenamesAfterEventsAreStoredTest.EVENT_TYPE, "{\"orderId\":7}");

        List<String> todaysListeners = listenerIds();
        List<String> orphans = jdbc
                .queryForList(
                        "select distinct listener_id from event_publication where completion_date is null",
                        String.class)
                .stream()
                .filter(id -> !todaysListeners.contains(id))
                .toList();

        assertThat(orphans).containsExactly(idBeforeTheRename);
        jdbc.update("delete from event_publication");
    }

    private List<String> listenerIds() {
        return application
                .getApplicationListeners()
                .stream()
                .filter(TransactionalApplicationListener.class::isInstance)
                .map(TransactionalApplicationListener.class::cast)
                .map(TransactionalApplicationListener::getListenerId)
                .sorted()
                .toList();
    }

    private JsonMapper strict() {
        return mapper
                .rebuild()
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    private String stored(String file) {
        try {
            return new ClassPathResource("stored-events/" + file)
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
