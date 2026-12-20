package dev.nothingthrew.case17_assignedid;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VersionedInvoiceRepository extends JpaRepository<VersionedInvoice, UUID> {
}
