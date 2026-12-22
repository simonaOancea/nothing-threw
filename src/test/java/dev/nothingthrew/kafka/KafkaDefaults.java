package dev.nothingthrew.kafka;

import java.util.Arrays;
import java.util.List;

import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.Environment;

/** For tests that claim "by default": which spring.kafka properties does this application set? */
public final class KafkaDefaults {

    private KafkaDefaults() {
    }

    public static List<String> springKafkaPropertiesSetIn(Environment environment) {
        return ((ConfigurableEnvironment) environment)
                .getPropertySources()
                .stream()
                .filter(EnumerablePropertySource.class::isInstance)
                .map(EnumerablePropertySource.class::cast)
                .flatMap(source -> Arrays.stream(source.getPropertyNames()))
                .filter(name -> name
                        .toLowerCase()
                        .replace('_', '.')
                        .startsWith("spring.kafka"))
                .distinct()
                .toList();
    }
}
