package dev.nothingthrew.case18_checkedexception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// Same code, with @EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS).
@PlainSpringTest
@Import(RollbackOnAllExceptions.class)
class RollbackOnAllExceptionsTest {

    @Autowired
    Checkout checkout;

    @Autowired
    CheckoutWithClassLevelRule checkoutWithClassLevelRule;

    @Autowired
    PaymentGateway payments;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("delete from orders");
        payments.reset();
        payments.declineEverything();
    }

    @Test
    void withTheSwitchACheckedExceptionRollsThePlainTransactionalMethodBack() {
        assertThatThrownBy(() -> checkout.checkout("Ada", 100))
                .isInstanceOf(PaymentDeclinedException.class);

        assertThat(orderRows()).isZero();
    }

    @Test
    void withTheSwitchTheMethodThatLostItsClassLevelRuleRollsBackToo() {
        assertThatThrownBy(() -> checkoutWithClassLevelRule.checkoutWithTimeout("Ada", 100))
                .isInstanceOf(PaymentDeclinedException.class);

        assertThat(orderRows()).isZero();
    }

    private int orderRows() {
        return jdbc.queryForObject("select count(*) from orders", Integer.class);
    }
}
