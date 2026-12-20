package dev.nothingthrew.case25_copyproperties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Customer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
class CopyPropertiesTest {

    @Autowired
    Registrations registrations;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void propertyWithADifferentNameOrTypeIsSkippedWithoutAWord() {
        CustomerDraft draft = new CustomerDraft();

        BeanUtils.copyProperties(new CustomerForm("Ada", "ada@example.com", "7"), draft);   // nothing throws

        assertThat(draft.getName()).isEqualTo("Ada");   // same name, same type: copied
        assertThat(draft.getEmail()).isNull();          // "emailAddress" on one side, "email" on the other
        assertThat(draft.getVisits()).isZero();         // a String on one side, an int on the other
    }

    @Test
    void customerIsRegisteredWithoutTheEmailTheFormCarried() {
        Customer registered = registrations.register(new CustomerForm("Ada", "ada@example.com", "7"));

        Map<String, Object> row = jdbc.queryForMap("select name, email from customers where id = ?",
                registered.getId());
        assertThat(row)
                .containsEntry("name", "Ada")
                .containsEntry("email", null);
    }
}
