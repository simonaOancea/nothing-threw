package dev.nothingthrew.case32_failedsend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.case32_failedsend.aftercommit.AnnounceOrderPlaced;
import dev.nothingthrew.case32_failedsend.aftercommit.OrderService;
import dev.nothingthrew.domain.Order;
import dev.nothingthrew.kafka.KafkaFromOutside;
import dev.nothingthrew.kafka.KafkaTestcontainersConfiguration;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.kafka.KafkaContainer;

// The broker works, and then it stops answering for longer than the producer is willing to wait.
// Two ways to stop: the broker process is killed, or it is frozen. They take different paths in the client.
//
// NOT TESTED AT THE DEFAULT. Three waits of the Kafka client are shortened, so that the class does not run for
// minutes: max.block.ms from 60 seconds to 2, delivery.timeout.ms from 120 seconds to 3, and request.timeout.ms,
// which has to be smaller than that, from 30 seconds to 1.
//
// The broker of this class is not the shared one: the test kills it and starts it again, so it needs a host
// port that stays the same. Its address reaches the application as spring.kafka.bootstrap-servers.
@PlainSpringTest
@DirtiesContext
@Import(AnnounceOrderPlaced.class)
@TestPropertySource(properties = {
        "spring.kafka.producer.properties.max.block.ms=2000",
        "spring.kafka.producer.properties.delivery.timeout.ms=3000",
        "spring.kafka.producer.properties.request.timeout.ms=1000"})
@ExtendWith(OutputCaptureExtension.class)
class SendWhenTheBrokerStopsAnsweringTest {

    static final int HOST_PORT = freePort();

    static final KafkaContainer BROKER = new KafkaContainer(KafkaTestcontainersConfiguration.KAFKA)
            .withCreateContainerCmdModifier(command -> command
                    .getHostConfig()
                    .withPortBindings(new PortBinding(Ports.Binding.bindPort(HOST_PORT), new ExposedPort(9092))));

    static KafkaFromOutside kafka;

    @DynamicPropertySource
    static void startTheBroker(DynamicPropertyRegistry registry) {
        BROKER.start();
        kafka = new KafkaFromOutside(BROKER.getBootstrapServers());
        registry.add("spring.kafka.bootstrap-servers", BROKER::getBootstrapServers);
    }

    @AfterAll
    static void stopTheBroker() {
        kafka.close();
        BROKER.stop();
    }

    @TestConfiguration
    static class OrdersPlacedTopic {

        @Bean
        NewTopic ordersPlaced() {
            return TopicBuilder
                    .name(Topics.ORDERS_PLACED)
                    .partitions(1)
                    .build();
        }
    }

    @Autowired
    OrderService orders;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("delete from orders");
    }

    // A killed broker closes its connections. The client notices, forgets what it knew about the cluster
    // ("Rebootstrapping", the client's default since Kafka 4.0), and the next send() waits for max.block.ms.
    @Test
    void whenTheBrokerIsGoneSendWaitsAndThrows_andBehindAnAfterCommitListenerTheCallerSeesNothing(
            CapturedOutput output) throws InterruptedException {
        Order first = orders.placeOrder("Ada", 100);
        await().untilAsserted(() -> assertThat(messagesAbout(first)).hasSize(1));

        kill(BROKER);
        Order second;
        try {
            await().untilAsserted(() -> assertThat(output).containsPattern("\\[Producer .*\\] Rebootstrapping with"));
            long start = System.nanoTime();

            second = orders.placeOrder("Bob", 200);   // nothing throws

            assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofSeconds(2));
            assertThat(second.getId()).isNotNull();
            assertThat(output)
                    .containsPattern("ERROR .* TransactionSynchronization.afterCompletion threw exception")
                    .contains("KafkaException: Send failed")
                    .contains("TimeoutException: Topic orders.placed not present in metadata after 2000 ms");
        }
        finally {
            start(BROKER);
        }

        Thread.sleep(3_000);   // the broker is back. Time for the record to arrive after all, if it did.
        assertThat(messagesAbout(second)).isEmpty();    // Bob's message never went out
        assertThat(messagesAbout(first)).hasSize(1);
        assertThat(orderRowsFor("Bob")).isEqualTo(1);   // and Bob's order is committed
    }

    // A frozen broker keeps its connections open. send() returns at once, and the record waits in the client
    // until delivery.timeout.ms is over. Then the producer reports a failure. The request had already reached
    // the broker's side, so when the broker wakes up, it stores the record all the same.
    @Test
    void whenTheBrokerIsFrozenTheCallerSeesNothing_theSendIsLoggedAsFailed_andTheRecordArrivesAnyway(
            CapturedOutput output) {
        Order first = orders.placeOrder("Cleo", 100);
        await().untilAsserted(() -> assertThat(messagesAbout(first)).hasSize(1));

        freeze(BROKER);
        Order second;
        try {
            long start = System.nanoTime();

            second = orders.placeOrder("Dan", 200);   // nothing throws

            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
            assertThat(second.getId()).isNotNull();
            String payload = second.getId() + ",Dan";
            assertThat(output).doesNotContain("payload='" + payload + "'");
            await()
                    .atMost(Duration.ofSeconds(20))
                    .untilAsserted(() -> assertThat(output)
                            .containsPattern("ERROR .* o.s.k.support.LoggingProducerListener +: Exception thrown when "
                                    + "sending a message with key='null' and payload='" + payload + "' to topic "
                                    + "orders.placed")
                            .contains("TimeoutException: Expiring 1 record(s) for orders.placed-0")
                            .contains("The request has not been sent, or no server response has been received yet."));
        }
        finally {
            unfreeze(BROKER);
        }

        await()
                .atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> assertThat(messagesAbout(second)).hasSize(1));   // reported as failed, and there
    }

    private static List<String> messagesAbout(Order order) {
        return kafka
                .valuesIn(Topics.ORDERS_PLACED)
                .stream()
                .filter(value -> value.startsWith(order.getId() + ","))
                .toList();
    }

    private int orderRowsFor(String customer) {
        return jdbc.queryForObject("select count(*) from orders where customer = ?", Integer.class, customer);
    }

    private static void kill(KafkaContainer broker) {
        broker
                .getDockerClient()
                .killContainerCmd(broker.getContainerId())
                .exec();
    }

    private static void start(KafkaContainer broker) {
        broker
                .getDockerClient()
                .startContainerCmd(broker.getContainerId())
                .exec();
        await()
                .atMost(Duration.ofSeconds(60))
                .ignoreExceptions()
                .until(() -> kafka
                        .topics()
                        .contains(Topics.ORDERS_PLACED));
    }

    private static void freeze(KafkaContainer broker) {
        broker
                .getDockerClient()
                .pauseContainerCmd(broker.getContainerId())
                .exec();
    }

    private static void unfreeze(KafkaContainer broker) {
        broker
                .getDockerClient()
                .unpauseContainerCmd(broker.getContainerId())
                .exec();
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
        catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
