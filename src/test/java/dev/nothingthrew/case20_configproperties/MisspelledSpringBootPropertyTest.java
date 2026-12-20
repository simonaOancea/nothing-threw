package dev.nothingthrew.case20_configproperties;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.orm.jpa.support.OpenEntityManagerInViewInterceptor;
import org.springframework.test.context.TestPropertySource;

// The whole application with one of Spring Boot's own properties misspelled: "veiw" instead of "view".
@SpringBootTest(properties = "spring.jpa.open-in-veiw=false")
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
class MisspelledSpringBootPropertyTest {

    @Autowired
    ApplicationContext application;

    @Test
    void applicationStartsAndOpenInViewIsStillOn() {
        assertThat(application.getBeansOfType(OpenEntityManagerInViewInterceptor.class)).hasSize(1);
    }
}
