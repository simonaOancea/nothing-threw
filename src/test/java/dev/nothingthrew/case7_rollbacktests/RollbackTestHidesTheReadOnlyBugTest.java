package dev.nothingthrew.case7_rollbacktests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case2_joinedsettings.StockService;
import dev.nothingthrew.case4_readonlywrite.CustomerService;
import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

// The code under test is case 4: CustomerService.rename() runs with readOnly = true and loses its write.
@PlainSpringTest
class RollbackTestHidesTheReadOnlyBugTest {

    @Autowired
    CustomerService service;

    @Autowired
    StockService stock;

    @Autowired
    CustomerRepository customers;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    // The natural test: @Transactional, so it rolls back and leaves no data behind. It is green.
    @Test
    @Transactional
    void naturalRollbackTestIsGreen_theRenameLooksLikeItWorks() {
        long ada = newCustomer("Ada");

        service.rename(ada, "Grace");

        assertNameReadThroughTheRepository(ada, "Grace");
    }

    // Why it is green: the service joins the test's read-write transaction, and its readOnly flag is ignored.
    @Test
    @Transactional
    void insideATestTransactionAReadOnlyServiceMethodRunsReadWrite() {
        assertThat(stock.lookUpPrice().readOnly()).isFalse();   // declared: readOnly = true
    }

    // --- Changes to the natural test that do not help ---

    @Test
    @Transactional
    void addingAnExplicitFlushKeepsItGreen() {
        long ada = newCustomer("Ada");

        service.rename(ada, "Grace");
        entityManager.flush();
        entityManager.clear();   // forget the cached entity, so the next read comes from the database

        assertNameReadThroughTheRepository(ada, "Grace");
    }

    @Test
    @Transactional
    void committingTheTestTransactionKeepsItGreen_andReallyWritesTheRow() {
        long ada = newCustomer("Ada");

        service.rename(ada, "Grace");
        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertThat(nameInDatabase(ada)).isEqualTo("Grace");   // written under test, never written in production
    }

    // --- Changes that make the natural assertion fail ---

    @Test
    @Transactional
    void endingTheTestTransactionBeforeTheCallMakesTheNaturalAssertionFail() {
        long ada = newCustomer("Ada");
        TestTransaction.flagForCommit();
        TestTransaction.end();   // from here on the service gets its own transaction, as in production

        service.rename(ada, "Grace");

        assertThatThrownBy(() -> assertNameReadThroughTheRepository(ada, "Grace"))
                .isInstanceOf(AssertionError.class);
        assertThat(nameInDatabase(ada)).isEqualTo("Ada");
    }

    @Test   // no @Transactional on the test
    void withoutATestTransactionTheNaturalAssertionFails() {
        long ada = newCustomer("Ada");

        service.rename(ada, "Grace");

        assertThatThrownBy(() -> assertNameReadThroughTheRepository(ada, "Grace"))
                .isInstanceOf(AssertionError.class);
        assertThat(nameInDatabase(ada)).isEqualTo("Ada");
    }

    private long newCustomer(String name) {
        return customers
                .save(new Customer(name))
                .getId();
    }

    private void assertNameReadThroughTheRepository(long id, String expected) {
        Customer customer = customers
                .findById(id)
                .orElseThrow();
        assertThat(customer.getName()).isEqualTo(expected);
    }

    private String nameInDatabase(long id) {
        return jdbc.queryForObject("select name from customers where id = ?", String.class, id);
    }
}
