package dev.nothingthrew.case7_rollbacktests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case3_readonlycaller.CustomerProfileService;
import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

// The code under test is case 3: showProfile() is readOnly = true, and the visit its callee records is lost.
@PlainSpringTest
class RollbackTestHidesTheReadOnlyCallerBugTest {

    @Autowired
    CustomerProfileService profiles;

    @Autowired
    CustomerRepository customers;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    // The natural test: @Transactional, so it rolls back and leaves no data behind. It is green.
    @Test
    @Transactional
    void naturalRollbackTestIsGreen_theVisitLooksCounted() {
        long ada = newCustomer("Ada");

        profiles.showProfile(ada);

        assertVisitsReadThroughTheRepository(ada, 1);
    }

    // --- Changes to the natural test that do not help ---

    @Test
    @Transactional
    void addingAnExplicitFlushKeepsItGreen() {
        long ada = newCustomer("Ada");

        profiles.showProfile(ada);
        entityManager.flush();
        entityManager.clear();   // forget the cached entity, so the next read comes from the database

        assertVisitsReadThroughTheRepository(ada, 1);
    }

    @Test
    @Transactional
    void committingTheTestTransactionKeepsItGreen_andReallyCountsTheVisit() {
        long ada = newCustomer("Ada");

        profiles.showProfile(ada);
        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertThat(visitsInDatabase(ada)).isEqualTo(1);   // counted under test, never counted in production
    }

    // --- The change that makes the natural assertion fail ---

    @Test   // no @Transactional on the test
    void withoutATestTransactionTheNaturalAssertionFails() {
        long ada = newCustomer("Ada");

        profiles.showProfile(ada);

        assertThatThrownBy(() -> assertVisitsReadThroughTheRepository(ada, 1))
                .isInstanceOf(AssertionError.class);
        assertThat(visitsInDatabase(ada)).isZero();
    }

    private long newCustomer(String name) {
        return customers
                .save(new Customer(name))
                .getId();
    }

    private void assertVisitsReadThroughTheRepository(long id, int expected) {
        Customer customer = customers
                .findById(id)
                .orElseThrow();
        assertThat(customer.getVisits()).isEqualTo(expected);
    }

    private int visitsInDatabase(long id) {
        return jdbc.queryForObject("select visits from customers where id = ?", Integer.class, id);
    }
}
