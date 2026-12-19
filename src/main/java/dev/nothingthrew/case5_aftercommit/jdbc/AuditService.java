package dev.nothingthrew.case5_aftercommit.jdbc;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final JdbcTemplate jdbc;

    AuditService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void record(String message) {
        jdbc.update("insert into audit_log (message) values (?)", message);   // plain SQL instead of JPA
    }
}
