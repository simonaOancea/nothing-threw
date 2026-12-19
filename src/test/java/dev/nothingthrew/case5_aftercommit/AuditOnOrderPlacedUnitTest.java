package dev.nothingthrew.case5_aftercommit;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.nothingthrew.case5_aftercommit.broken.AuditOnOrderPlaced;
import dev.nothingthrew.case5_aftercommit.broken.AuditService;
import dev.nothingthrew.case5_aftercommit.broken.OrderService.OrderPlaced;
import org.junit.jupiter.api.Test;

// The test a team would naturally write for the listener. It is green for the broken variant.
class AuditOnOrderPlacedUnitTest {

    @Test
    void listenerRecordsAnAuditEntryForThePlacedOrder() {
        AuditService auditService = mock(AuditService.class);
        AuditOnOrderPlaced listener = new AuditOnOrderPlaced(auditService);

        listener.on(new OrderPlaced(42));

        verify(auditService).record("order 42 placed");
    }
}
