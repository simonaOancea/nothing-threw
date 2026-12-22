package dev.nothingthrew.kafka;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

// One real Kafka broker per Spring test context, on a random host port (9092 on the host stays free).
// Kept apart from TestcontainersConfiguration, so that cases 1 to 29 never start a broker.
// @ServiceConnection hands the address to Spring Boot. No spring.kafka property is set.
@TestConfiguration(proxyBeanMethods = false)
public class KafkaTestcontainersConfiguration {

    public static final DockerImageName KAFKA = DockerImageName.parse("apache/kafka:4.4.0");

    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        return new KafkaContainer(KAFKA);
    }

    @Bean
    KafkaFromOutside kafkaFromOutside(KafkaContainer container) {
        return new KafkaFromOutside(container.getBootstrapServers());
    }
}
