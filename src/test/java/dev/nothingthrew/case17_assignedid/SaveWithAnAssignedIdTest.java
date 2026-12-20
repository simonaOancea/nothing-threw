package dev.nothingthrew.case17_assignedid;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Customer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
class SaveWithAnAssignedIdTest {

    @Autowired
    Invoicing invoicing;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void changeMadeAfterSaveIsLostWhenTheIdWasAssignedByTheApplication() {
        Invoice returned = invoicing.issue("Ada");   // nothing throws

        assertThat(returned.getStatus()).isEqualTo("SENT");   // what the caller gets
        assertThat(statusInDatabase("invoices", returned.getId())).isEqualTo("DRAFT");
    }

    @Test
    void samePatternWithAGeneratedIdKeepsTheChange() {
        Customer returned = invoicing.register("Ada");

        assertThat(jdbc.queryForObject("select name from customers where id = ?", String.class, returned.getId()))
                .isEqualTo("Ada");
    }

    @Test
    void workingWithWhatSaveReturnsKeepsTheChange() {
        Invoice returned = invoicing.issueUsingWhatSaveReturns("Ada");

        assertThat(statusInDatabase("invoices", returned.getId())).isEqualTo("SENT");
    }

    @Test
    void withAVersionFieldTheSameCodeKeepsTheChange() {
        VersionedInvoice returned = invoicing.issueVersioned("Ada");

        assertThat(statusInDatabase("versioned_invoices", returned.getId())).isEqualTo("SENT");
    }

    private String statusInDatabase(String table, Object id) {
        return jdbc.queryForObject("select status from " + table + " where id = ?", String.class, id);
    }
}
