package dev.nothingthrew.case4_readonlywrite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Customer;
import dev.nothingthrew.domain.CustomerRepository;
import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.FlushMode;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@PlainSpringTest
class ReadOnlyWriteTest {

    @Autowired
    CustomerService service;

    @Autowired
    CustomerRepository customers;

    @Autowired
    OrderRepository orders;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    @Autowired
    PlatformTransactionManager transactionManager;

    long ada;

    @BeforeEach
    void oneCustomer() {
        jdbc.update("delete from audit_log");
        jdbc.update("delete from orders");
        jdbc.update("delete from customers");
        ada = customers
                .save(new Customer("Ada"))
                .getId();
    }

    // --- A changed managed entity ---

    @Test
    void readOnlyTransactionSilentlyDropsTheChangeToAManagedEntity() {
        Customer returned = service.rename(ada, "Grace");   // nothing throws

        assertThat(returned.getName()).isEqualTo("Grace");
        assertThat(nameInDatabase()).isEqualTo("Ada");
    }

    @Test
    void readWriteTransactionOnTheMethodWritesTheChange() {
        service.renameInReadWriteTransaction(ada, "Grace");

        assertThat(nameInDatabase()).isEqualTo("Grace");
    }

    @Test
    void insideAReadOnlyTransactionHibernateFlushesManuallyAndStopsTrackingLoadedEntities() {
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);

        readOnly.executeWithoutResult(status -> {
            Session session = entityManager.unwrap(Session.class);
            Customer customer = entityManager.find(Customer.class, ada);
            customer.rename("Grace");

            assertThat(session.getHibernateFlushMode()).isEqualTo(FlushMode.MANUAL);
            assertThat(session.isReadOnly(customer)).isTrue();
            assertThat(session.isDirty()).isFalse();   // Hibernate itself no longer knows about the change
        });
    }

    @Test
    void callingSaveOnTheChangedEntityDoesNotHelp() {
        service.renameAndSave(ada, "Grace");

        assertThat(nameInDatabase()).isEqualTo("Ada");
    }

    @Test
    void evenAnExplicitFlushWritesNothingAndThrowsNothing() {
        service.renameAndFlush(ada, "Grace");

        assertThat(nameInDatabase()).isEqualTo("Ada");
    }

    // --- A new entity ---

    @Test
    void newEntityWithIdentityIdIsRejectedByPostgres() {
        assertThatThrownBy(() -> service.audit("renamed"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("cannot execute INSERT in a read-only transaction");

        assertThat(count("audit_log")).isZero();
    }

    @Test
    void newEntityWithSequenceIdFetchedPerInsertIsRejectedByPostgres() {
        assertThatThrownBy(() -> service.register("Grace"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("cannot execute nextval() in a read-only transaction");

        assertThat(count("customers")).isEqualTo(1);   // only Ada
    }

    @Test
    void newEntityWithPooledSequenceIdIsSilentlyDroppedWhileThePoolHasIds() {
        makeSureThePoolHasIds();

        Order returned = service.placeOrder("Ada", 100);   // nothing throws

        assertThat(returned.getId()).isNotNull();          // it even has an id
        assertThat(count("orders")).isZero();
    }

    @Test
    void pooledSequenceSaveTurnsLoudOnlyWhenThePoolRunsDry() {
        makeSureThePoolHasIds();

        int silentSaves = 0;
        DataAccessException failure = null;
        while (failure == null && silentSaves < 60) {
            try {
                service.placeOrder("Ada", 100);
                silentSaves++;
            } catch (DataAccessException e) {
                failure = e;
            }
        }

        assertThat(silentSaves).isBetween(1, 49);
        assertThat(failure).hasMessageContaining("cannot execute nextval() in a read-only transaction");
        assertThat(count("orders")).isZero();
    }

    // Hibernate fetches order ids from the sequence in blocks of 50 and hands them out from memory.
    // Normal saves until an id lands inside a block: after that, at least one id is waiting in memory.
    private void makeSureThePoolHasIds() {
        long id;
        do {
            id = orders
                    .save(new Order("warm-up", 1))
                    .getId();
        } while ((id - 1) % 50 == 0);
        jdbc.update("delete from orders");
    }

    private String nameInDatabase() {
        return jdbc.queryForObject("select name from customers where id = ?", String.class, ada);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
