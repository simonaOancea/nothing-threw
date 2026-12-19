package dev.nothingthrew.case3_readonlycaller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case3_readonlycaller.CustomerProfileService.CustomerProfile;
import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
class ReadOnlyCallerTest {

    @Autowired
    CustomerProfileService profiles;

    @Autowired
    VisitCounter visitCounter;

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
    void calleeOnItsOwnWritesTheVisit() {
        visitCounter.recordVisit(ada);

        assertThat(visitsInDatabase()).isEqualTo(1);
    }

    @Test
    void readOnlyCallerSilentlyDropsCalleeWrite() {
        CustomerProfile profile = profiles.showProfile(ada);   // nothing throws

        assertThat(profile.visits()).isEqualTo(1);       // the caller even sees the new value
        assertThat(visitsInDatabase()).isZero();         // the database never does
    }

    @Test
    void readOnlyCallerMakesPostgresRejectTheSameWriteSentAsSql() {
        assertThatThrownBy(() -> profiles.showProfileCountingWithJdbc(ada))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("cannot execute UPDATE in a read-only transaction");

        assertThat(visitsInDatabase()).isZero();
    }

    private int visitsInDatabase() {
        return jdbc.queryForObject("select visits from customers where id = ?", Integer.class, ada);
    }
}
