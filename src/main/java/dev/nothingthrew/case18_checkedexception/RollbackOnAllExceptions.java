package dev.nothingthrew.case18_checkedexception;

import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.RollbackOn;

// The application-wide switch, new in Spring Framework 6.2.
// Deliberately not a @Configuration, so the other cases keep the default. A test adds it with @Import.
@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)
public class RollbackOnAllExceptions {
}
