package dev.nothingthrew.case3_readonlycaller;

import dev.nothingthrew.domain.CustomerRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VisitCounter {

    private final CustomerRepository customers;
    private final JdbcTemplate jdbc;

    VisitCounter(CustomerRepository customers, JdbcTemplate jdbc) {
        this.customers = customers;
        this.jdbc = jdbc;
    }

    // Changes a managed entity. Hibernate is expected to write it at commit.
    @Transactional
    public void recordVisit(long customerId) {
        customers
                .findById(customerId)
                .orElseThrow()
                .recordVisit();
    }

    // The same write as plain SQL, sent to the database straight away.
    @Transactional
    public void recordVisitWithJdbc(long customerId) {
        jdbc.update("update customers set visits = visits + 1 where id = ?", customerId);
    }
}
