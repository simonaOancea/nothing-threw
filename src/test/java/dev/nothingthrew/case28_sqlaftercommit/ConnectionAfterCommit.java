package dev.nothingthrew.case28_sqlaftercommit;

import java.sql.Connection;
import java.util.concurrent.atomic.AtomicReference;

import dev.nothingthrew.domain.AuditEntry;
import dev.nothingthrew.domain.AuditLog;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

// Test helper: runs a JPA transaction and asks the connection, right after the commit, whether auto-commit is on.
// That is the moment at which an after-commit listener runs.
final class ConnectionAfterCommit {

    private ConnectionAfterCommit() {
    }

    static boolean autoCommitSeenAfterCommit(TransactionTemplate transaction, AuditLog auditLog, JdbcTemplate jdbc) {
        AtomicReference<Boolean> seen = new AtomicReference<>();
        transaction.executeWithoutResult(status -> {
            auditLog.saveAndFlush(new AuditEntry("something to commit"));
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int completionStatus) {
                    seen.set(jdbc.execute((ConnectionCallback<Boolean>) Connection::getAutoCommit));
                }
            });
        });
        return seen.get();
    }
}
