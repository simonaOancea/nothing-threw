package dev.nothingthrew.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLog extends JpaRepository<AuditEntry, Long> {
}
