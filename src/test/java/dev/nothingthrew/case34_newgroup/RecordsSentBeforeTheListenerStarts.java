package dev.nothingthrew.case34_newgroup;

import dev.nothingthrew.kafka.KafkaFromOutside;
import org.springframework.context.SmartLifecycle;

/**
 * Test support: puts three records into the topic while the application starts, after the topic was created
 * and before any Kafka listener starts. Listener containers start in a late lifecycle phase; this bean
 * starts in phase 0.
 */
class RecordsSentBeforeTheListenerStarts implements SmartLifecycle {

    private final KafkaFromOutside kafka;
    private volatile boolean running;

    RecordsSentBeforeTheListenerStarts(KafkaFromOutside kafka) {
        this.kafka = kafka;
    }

    @Override
    public void start() {
        kafka.send("orders.paid", "order-1");
        kafka.send("orders.paid", "order-2");
        kafka.send("orders.paid", "order-3");
        running = true;
    }

    @Override
    public void stop() {
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return 0;
    }
}
