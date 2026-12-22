package dev.nothingthrew.kafka;

import static org.awaitility.Awaitility.await;

import java.time.Duration;

import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.MessageListenerContainer;

/** Waiting for a listener to be ready, without setting a Kafka property for it. */
public final class Listeners {

    private Listeners() {
    }

    // A new consumer group starts at the end of its topic by default (case 34). So a test must not send
    // before the listener has its partition, or the listener would never see the record.
    public static void awaitAssignment(KafkaListenerEndpointRegistry registry, String listenerId) {
        MessageListenerContainer container = registry.getListenerContainer(listenerId);
        await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> !container
                        .getAssignedPartitions()
                        .isEmpty());
    }

    /** Waits until the group has committed everything that is in the topic: the listener is idle. */
    public static void awaitIdle(KafkaFromOutside kafka, String group, String topic) {
        await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> {
                    long end = kafka.endOffset(topic);
                    Long committed = kafka.committedOffset(group, topic);
                    return committed == null ? end == 0 : committed == end;
                });
    }
}
