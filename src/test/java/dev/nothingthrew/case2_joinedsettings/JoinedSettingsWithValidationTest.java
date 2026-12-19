package dev.nothingthrew.case2_joinedsettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;

// Same code, with setValidateExistingTransaction(true) on the transaction manager.
@PlainSpringTest
@ActiveProfiles("validate-existing-transaction")
class JoinedSettingsWithValidationTest {

    @Autowired
    CheckoutService checkout;

    @Test
    void validationRejectsAnIsolationMismatch() {
        assertThatThrownBy(() -> checkout.checkout(StockService::countStock))
                .isInstanceOf(IllegalTransactionStateException.class)
                .hasMessageContaining("specifies isolation level which is incompatible with existing transaction");
    }

    @Test
    void validationRejectsAReadWriteMethodInsideAReadOnlyCaller() {
        assertThatThrownBy(() -> checkout.preview(StockService::reserve))
                .isInstanceOf(IllegalTransactionStateException.class)
                .hasMessageContaining("is not marked as read-only but existing transaction is");
    }

    @Test
    void validationDoesNotCatchAReadOnlyMethodInsideAReadWriteCaller() throws Exception {
        TransactionSettings got = checkout.checkout(StockService::lookUpPrice);

        assertThat(got.readOnly()).isFalse();   // still ignored, still silent
    }

    @Test
    void validationDoesNotCatchAnIgnoredTimeout() throws Exception {
        TransactionSettings got = checkout.checkout(StockService::slowRecount);

        assertThat(got).isNotNull();   // still ignored, still silent
    }
}
