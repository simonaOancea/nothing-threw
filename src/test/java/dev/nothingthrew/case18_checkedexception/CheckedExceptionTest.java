package dev.nothingthrew.case18_checkedexception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
class CheckedExceptionTest {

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
    }

    // The caller is told the payment failed. Nobody is told that the order was committed anyway.
    @Test
    void checkedExceptionReachesTheCallerAndTheOrderIsCommittedAnyway() {
        payments.declineEverything();

        assertThatThrownBy(() -> checkout.checkout("Ada", 100))
                .isInstanceOf(PaymentDeclinedException.class);

        assertThat(orderRows()).isEqualTo(1);
    }

    @Test
    void runtimeExceptionFromTheSameLineRollsTheOrderBack() {
        payments.becomeUnreachable();

        assertThatThrownBy(() -> checkout.checkout("Ada", 100))
                .isInstanceOf(IllegalStateException.class);

        assertThat(orderRows()).isZero();
    }

    @Test
    void rollbackForOnTheMethodRollsTheOrderBack() {
        payments.declineEverything();

        assertThatThrownBy(() -> checkout.checkoutRollingBackOnAnyException("Ada", 100))
                .isInstanceOf(PaymentDeclinedException.class);

        assertThat(orderRows()).isZero();
    }

    @Test
    void rollbackForOnTheClassRollsTheOrderBack() {
        payments.declineEverything();

        assertThatThrownBy(() -> checkoutWithClassLevelRule.checkout("Ada", 100))
                .isInstanceOf(PaymentDeclinedException.class);

        assertThat(orderRows()).isZero();
    }

    @Test
    void methodWithItsOwnTransactionalLosesTheClassLevelRollbackRule() {
        payments.declineEverything();

        assertThatThrownBy(() -> checkoutWithClassLevelRule.checkoutWithTimeout("Ada", 100))
                .isInstanceOf(PaymentDeclinedException.class);

        assertThat(orderRows()).isEqualTo(1);
    }

    private int orderRows() {
        return jdbc.queryForObject("select count(*) from orders", Integer.class);
    }
}
