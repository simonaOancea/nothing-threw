package dev.nothingthrew.case2_joinedsettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.TransactionTimedOutException;

@PlainSpringTest
class JoinedSettingsTest {

    @Autowired
    StockService stock;

    @Autowired
    CheckoutService checkout;

    // --- Called directly, every method gets the transaction it declared. ---

    @Test
    void calledDirectly_serializableMethodRunsSerializable() {
        assertThat(stock.countStock().isolation()).isEqualTo("serializable");
    }

    @Test
    void calledDirectly_readOnlyMethodRunsReadOnly() {
        assertThat(stock.lookUpPrice().readOnly()).isTrue();
    }

    @Test
    void calledDirectly_readWriteMethodRunsReadWrite() {
        assertThat(stock.reserve().readOnly()).isFalse();
    }

    @Test
    void calledDirectly_oneSecondTimeoutIsEnforced() {
        assertThatThrownBy(() -> stock.slowRecount())
                .isInstanceOf(TransactionTimedOutException.class);
    }

    // --- Called from a method that already has a transaction, the declared settings are ignored. ---

    @Test
    void joiningMethodSilentlyLosesItsIsolationLevel() throws Exception {
        TransactionSettings got = checkout.checkout(StockService::countStock);

        assertThat(got.isolation()).isEqualTo("read committed");   // declared: SERIALIZABLE
    }

    @Test
    void joiningMethodSilentlyLosesItsReadOnlyFlag() throws Exception {
        TransactionSettings got = checkout.checkout(StockService::lookUpPrice);

        assertThat(got.readOnly()).isFalse();   // declared: readOnly = true
    }

    @Test
    void joiningMethodSilentlyLosesItsTimeout() throws Exception {
        TransactionSettings got = checkout.checkout(StockService::slowRecount);

        assertThat(got).isNotNull();   // declared: timeout = 1, ran for 1.5 seconds, nothing threw
    }

    @Test
    void readWriteMethodJoiningAReadOnlyCallerSilentlyRunsReadOnly() throws Exception {
        TransactionSettings got = checkout.preview(StockService::reserve);

        assertThat(got.readOnly()).isTrue();   // declared: read-write
    }
}
