package dev.nothingthrew.case4_readonlywrite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;

// Same code, with setValidateExistingTransaction(true) on the transaction manager.
@PlainSpringTest
@ActiveProfiles("validate-existing-transaction")
class ReadOnlyWriteWithValidationTest {

    @Autowired
    CustomerService service;

    @Autowired
    CustomerRepository customers;

    @Autowired
    JdbcTemplate jdbc;

    long ada;

    @BeforeEach
    void oneCustomer() {
        jdbc.update("delete from customers");
        ada = customers
                .save(new Customer("Ada"))
                .getId();
    }

    @Test
    void validationDoesNotCatchAChangeLeftToDirtyChecking() {
        service.rename(ada, "Grace");   // no inner @Transactional method is called, so nothing is validated

        assertThat(nameInDatabase()).isEqualTo("Ada");
    }

    @Test
    void validationMakesRepositorySaveThrowInsideAReadOnlyTransaction() {
        // Spring Data's save() is itself @Transactional (read-write), so it is a joining method.
        assertThatThrownBy(() -> service.renameAndSave(ada, "Grace"))
                .isInstanceOf(IllegalTransactionStateException.class)
                .hasMessageContaining("is not marked as read-only but existing transaction is");

        assertThat(nameInDatabase()).isEqualTo("Ada");
    }

    private String nameInDatabase() {
        return jdbc.queryForObject("select name from customers where id = ?", String.class, ada);
    }
}
