package dev.nothingthrew.case5_aftercommit;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Properties;

import dev.nothingthrew.NothingThrewApplication;
import dev.nothingthrew.TestcontainersConfiguration;
import dev.nothingthrew.case5_aftercommit.refused.TransactionalAuditOnOrderPlaced;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.core.io.support.PropertiesLoaderUtils;

class TransactionalListenerRefusedAtStartupTest {

    // Starts the whole application with one extra bean: a listener that is @Transactional itself.
    @Test
    void applicationRefusesToStartWithATransactionalAfterCommitListener() throws Exception {
        Properties plainSpring = PropertiesLoaderUtils.loadAllProperties("plain-spring.properties");
        SpringApplicationBuilder application = new SpringApplicationBuilder(
                NothingThrewApplication.class,
                TestcontainersConfiguration.class,
                TransactionalAuditOnOrderPlaced.class)
                .properties(plainSpring)
                .properties("server.port=0");

        assertThatThrownBy(application::run)
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("@TransactionalEventListener method must not be annotated with @Transactional "
                        + "unless when declared as REQUIRES_NEW or NOT_SUPPORTED");
    }
}
