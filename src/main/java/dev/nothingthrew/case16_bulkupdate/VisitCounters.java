package dev.nothingthrew.case16_bulkupdate;

import dev.nothingthrew.domain.Customer;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface VisitCounters extends Repository<Customer, Long> {

    // One UPDATE statement, so two requests at the same time cannot lose a visit.
    @Modifying
    @Query("update Customer c set c.visits = c.visits + 1 where c.id = :id")
    int recordVisit(long id);

    @Modifying(clearAutomatically = true)
    @Query("update Customer c set c.visits = c.visits + 1 where c.id = :id")
    int recordVisitAndClear(long id);
}
