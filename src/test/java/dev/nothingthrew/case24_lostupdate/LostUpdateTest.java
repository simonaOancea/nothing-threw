package dev.nothingthrew.case24_lostupdate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import dev.nothingthrew.PlainSpringTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

// Two requests for the same contact at the same time. One changes the email, the other changes the phone.
@PlainSpringTest
class LostUpdateTest {

    @Autowired
    ContactService contacts;

    @Autowired
    EmailCheck emailCheck;

    @Autowired
    EntityManager entityManager;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void letGo() {
        emailCheck.letGo();
    }

    @Test
    void changeToTheEmailSilentlyUndoesTheOtherRequestsChangeToThePhone() throws Exception {
        long id = store(new Contact("old@example.com", "111"));

        CompletableFuture<Void> emailChange = startEmailChangeAndPauseItAfterItsRead(Contact.class, id);
        contacts.changePhone(Contact.class, id, "222");   // commits while the email change waits
        assertThat(row("contacts", id)).containsEntry("phone", "222");
        emailCheck.letGo();
        emailChange.get();                                // returns normally: nothing throws

        assertThat(row("contacts", id))
                .containsEntry("email", "new@example.com")
                .containsEntry("phone", "111");           // the new phone number is gone
    }

    @Test
    void sameEmailChangeWrittenAsSqlKeepsThePhone() throws Exception {
        long id = store(new Contact("old@example.com", "111"));

        emailCheck.hold();
        CompletableFuture<Void> emailChange = CompletableFuture
                .runAsync(() -> contacts.changeEmailWithSql(id, "new@example.com"));
        await().until(emailCheck::someoneIsWaiting);
        contacts.changePhone(Contact.class, id, "222");
        emailCheck.letGo();
        emailChange.get();

        assertThat(row("contacts", id))
                .containsEntry("email", "new@example.com")
                .containsEntry("phone", "222");
    }

    @Test
    void withAVersionFieldTheSecondCommitThrows() {
        long id = store(new VersionedContact("old@example.com", "111"));

        CompletableFuture<Void> emailChange = startEmailChangeAndPauseItAfterItsRead(VersionedContact.class, id);
        contacts.changePhone(VersionedContact.class, id, "222");
        emailCheck.letGo();

        assertThatThrownBy(emailChange::get)
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(row("versioned_contacts", id))
                .containsEntry("email", "old@example.com")
                .containsEntry("phone", "222");
    }

    @Test
    void withDynamicUpdateBothChangesSurvive() throws Exception {
        long id = store(new DynamicUpdateContact("old@example.com", "111"));

        CompletableFuture<Void> emailChange = startEmailChangeAndPauseItAfterItsRead(DynamicUpdateContact.class, id);
        contacts.changePhone(DynamicUpdateContact.class, id, "222");
        emailCheck.letGo();
        emailChange.get();

        assertThat(row("dynamic_update_contacts", id))
                .containsEntry("email", "new@example.com")
                .containsEntry("phone", "222");
    }

    private CompletableFuture<Void> startEmailChangeAndPauseItAfterItsRead(
            Class<? extends ContactDetails> type, long id) {
        emailCheck.hold();
        CompletableFuture<Void> emailChange = CompletableFuture
                .runAsync(() -> contacts.changeEmail(type, id, "new@example.com"));
        await().until(emailCheck::someoneIsWaiting);
        return emailChange;
    }

    private long store(ContactDetails contact) {
        return transaction.execute(status -> {
            entityManager.persist(contact);
            return contact.getId();
        });
    }

    private Map<String, Object> row(String table, long id) {
        return jdbc.queryForMap("select email, phone from " + table + " where id = ?", id);
    }
}
