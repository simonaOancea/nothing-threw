package dev.nothingthrew.case3_readonlycaller;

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
class ReadOnlyCallerWithValidationTest {

    @Autowired
    CustomerProfileService profiles;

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
    void validationMakesTheWritingCalleeThrowInsideAReadOnlyCaller() {
        assertThatThrownBy(() -> profiles.showProfile(ada))
                .isInstanceOf(IllegalTransactionStateException.class)
                .hasMessageContaining("is not marked as read-only but existing transaction is");

        assertThat(jdbc.queryForObject("select visits from customers where id = ?", Integer.class, ada)).isZero();
    }
}
