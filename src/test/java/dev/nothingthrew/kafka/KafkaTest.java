package dev.nothingthrew.kafka;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import dev.nothingthrew.TestcontainersConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

/**
 * The whole application against PostgreSQL and a real Kafka broker, with Spring Modulith's event publication
 * registry switched off, as in {@code @PlainSpringTest}. Cases 30 and later use it.
 *
 * <p>{@code @DirtiesContext} closes the application after the test class. Its Kafka listeners stop with it,
 * so they do not keep polling and logging under the tests of other cases.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@Import({TestcontainersConfiguration.class, KafkaTestcontainersConfiguration.class})
@TestPropertySource("classpath:plain-spring.properties")
@DirtiesContext
public @interface KafkaTest {
}
