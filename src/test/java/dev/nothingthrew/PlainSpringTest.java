package dev.nothingthrew;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * The whole application against PostgreSQL, with Spring Modulith's event publication registry switched off
 * (see plain-spring.properties). Cases 1 to 7 are claims about Spring Framework and Hibernate, so they run
 * without Modulith in the way.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@TestPropertySource("classpath:plain-spring.properties")
public @interface PlainSpringTest {
}
