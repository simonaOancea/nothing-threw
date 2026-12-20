package dev.nothingthrew.case24_lostupdate;

import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// One service for the three entity variants. The entity class is a parameter so the code stays the same.
@Service
public class ContactService {

    private final EntityManager entityManager;
    private final EmailCheck emailCheck;
    private final JdbcTemplate jdbc;

    ContactService(EntityManager entityManager, EmailCheck emailCheck, JdbcTemplate jdbc) {
        this.entityManager = entityManager;
        this.emailCheck = emailCheck;
        this.jdbc = jdbc;
    }

    @Transactional
    public void changeEmail(Class<? extends ContactDetails> type, long id, String newEmail) {
        ContactDetails contact = entityManager.find(type, id);   // loads email AND phone
        emailCheck.verify(newEmail);                              // slow. Meanwhile someone changes the phone.
        contact.changeEmail(newEmail);                            // at commit: update … set email=?, phone=? where id=?
    }

    @Transactional
    public void changePhone(Class<? extends ContactDetails> type, long id, String newPhone) {
        ContactDetails contact = entityManager.find(type, id);
        contact.changePhone(newPhone);
    }

    // The same change written as SQL: one column.
    @Transactional
    public void changeEmailWithSql(long id, String newEmail) {
        emailCheck.verify(newEmail);
        jdbc.update("update contacts set email = ? where id = ?", newEmail, id);
    }
}
