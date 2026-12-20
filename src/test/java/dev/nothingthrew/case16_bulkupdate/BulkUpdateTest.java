package dev.nothingthrew.case16_bulkupdate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
class BulkUpdateTest {

    @Autowired
    CheckIn checkIn;

    @Autowired
    CustomerRepository customers;

    @Autowired
    JdbcTemplate jdbc;

    long ada;

    @BeforeEach
    void oneCustomerWithoutVisits() {
        ada = customers
                .save(new Customer("Ada"))
                .getId();
    }

    @Test
    void afterTheBulkUpdateTheSameTransactionStillReadsTheOldCounter() {
        Customer returned = checkIn.checkIn(ada);

        assertThat(returned.getVisits()).isZero();        // what the code sees
        assertThat(row()).containsEntry("visits", 1);     // what the database holds
    }

    @Test
    void changingTheCustomerLoadedBeforeTheBulkUpdateWritesTheOldCounterBack() {
        checkIn.checkInAs(ada, "Ada L.");   // nothing throws

        assertThat(row())
                .containsEntry("name", "Ada L.")
                .containsEntry("visits", 0);   // the visit is gone
    }

    @Test
    void withClearAutomaticallyTheVisitSurvivesAndTheRenameIsLostInstead() {
        Customer returned = checkIn.checkInAsWithClearAutomatically(ada, "Ada L.");   // nothing throws

        assertThat(returned.getName()).isEqualTo("Ada L.");
        assertThat(row())
                .containsEntry("name", "Ada")
                .containsEntry("visits", 1);
    }

    @Test
    void bulkUpdateBeforeLoadingTheCustomerKeepsBoth() {
        checkIn.checkInAsUpdatingFirst(ada, "Ada L.");

        assertThat(row())
                .containsEntry("name", "Ada L.")
                .containsEntry("visits", 1);
    }

    private Map<String, Object> row() {
        return jdbc.queryForMap("select name, visits from customers where id = ?", ada);
    }
}
