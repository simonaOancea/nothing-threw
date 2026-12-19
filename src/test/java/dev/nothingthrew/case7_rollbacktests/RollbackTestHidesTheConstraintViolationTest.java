package dev.nothingthrew.case7_rollbacktests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Customer;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

// The scenario from Spring's testing reference ("Avoid false positives when testing ORM code"), in this domain.
@PlainSpringTest
class RollbackTestHidesTheConstraintViolationTest {

    static final String DUPLICATE = "duplicate key value violates unique constraint";

    @Autowired
    SignupService signup;

    @Autowired
    EntityManager entityManager;

    // The natural test: @Transactional, so it rolls back. It is green: the second INSERT is never sent.
    @Test
    @Transactional
    void naturalRollbackTestIsGreen_aTakenEmailLooksAccepted() {
        String email = newEmail();
        signup.signUp("Ada", email);

        Customer second = signup.signUp("Grace", email);   // nothing throws

        assertThat(second.getId()).isNotNull();
    }

    @Test
    @Transactional
    void addingAnExplicitFlushMakesItFail() {
        String email = newEmail();
        signup.signUp("Ada", email);
        signup.signUp("Grace", email);

        assertThatThrownBy(() -> entityManager.flush())
                .rootCause()
                .hasMessageContaining(DUPLICATE);
    }

    @Test
    @Transactional
    void committingTheTestTransactionMakesItFail() {
        String email = newEmail();
        signup.signUp("Ada", email);
        signup.signUp("Grace", email);
        TestTransaction.flagForCommit();

        assertThatThrownBy(TestTransaction::end)
                .rootCause()
                .hasMessageContaining(DUPLICATE);
    }

    @Test   // no @Transactional on the test
    void withoutATestTransactionTheSecondSignUpThrows() {
        String email = newEmail();
        signup.signUp("Ada", email);

        assertThatThrownBy(() -> signup.signUp("Grace", email))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause()
                .hasMessageContaining(DUPLICATE);
    }

    private String newEmail() {
        return "ada-" + UUID.randomUUID() + "@example.com";
    }
}
