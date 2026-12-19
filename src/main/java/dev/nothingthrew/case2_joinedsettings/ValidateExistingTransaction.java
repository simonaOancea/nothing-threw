package dev.nothingthrew.case2_joinedsettings;

import org.springframework.boot.transaction.autoconfigure.TransactionManagerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;

// The switch from the Spring reference. Off unless the "validate-existing-transaction" profile is active.
@Configuration
@Profile("validate-existing-transaction")
public class ValidateExistingTransaction {

    @Bean
    TransactionManagerCustomizer<AbstractPlatformTransactionManager> validateExistingTransaction() {
        return transactionManager -> transactionManager.setValidateExistingTransaction(true);
    }
}
