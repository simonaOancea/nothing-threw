package dev.nothingthrew.kafka;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.IsolationLevel;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;

/**
 * Looks at the broker from outside the application: a plain Kafka producer, consumer and admin client of its own.
 * A test never checks a result through the KafkaTemplate or the listener that is under test.
 * Every topic in these tests has one partition, so "the offset" always means partition 0.
 */
public class KafkaFromOutside implements AutoCloseable {

    private static final long TIMEOUT_SECONDS = 15;

    private final String bootstrapServers;
    private Admin admin;
    private KafkaProducer<String, String> producer;

    public KafkaFromOutside(String bootstrapServers) {
        this.bootstrapServers = bootstrapServers;
    }

    public String bootstrapServers() {
        return bootstrapServers;
    }

    /** Sends one record and waits until the broker has confirmed it. Returns its offset. */
    public long send(String topic, String value) {
        return send(topic, null, value);
    }

    public long send(String topic, String key, String value) {
        try {
            return producer()
                    .send(new ProducerRecord<>(topic, key, value))
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .offset();
        }
        catch (Exception e) {
            throw new IllegalStateException("could not send to " + topic, e);
        }
    }

    public long sendBytes(String topic, byte[] value) {
        Map<String, Object> config = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class);
        try (KafkaProducer<byte[], byte[]> producer = new KafkaProducer<>(config)) {
            return producer
                    .send(new ProducerRecord<>(topic, value))
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .offset();
        }
        catch (Exception e) {
            throw new IllegalStateException("could not send to " + topic, e);
        }
    }

    /** Every committed value in the topic, from the first offset on, read without a consumer group. */
    public List<String> valuesIn(String topic) {
        return valuesIn(topic, IsolationLevel.READ_COMMITTED);
    }

    public List<String> valuesIn(String topic, IsolationLevel isolationLevel) {
        return recordsIn(topic, isolationLevel)
                .stream()
                .map(ConsumerRecord::value)
                .toList();
    }

    public List<ConsumerRecord<String, String>> recordsIn(String topic) {
        return recordsIn(topic, IsolationLevel.READ_COMMITTED);
    }

    public List<ConsumerRecord<String, String>> recordsIn(String topic, IsolationLevel isolationLevel) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.ISOLATION_LEVEL_CONFIG, isolationLevel.toString().toLowerCase(),
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        TopicPartition partition = new TopicPartition(topic, 0);
        List<ConsumerRecord<String, String>> records = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
            if (consumer.listTopics(Duration.ofSeconds(TIMEOUT_SECONDS)).get(topic) == null) {
                return records;   // the topic does not exist
            }
            consumer.assign(Set.of(partition));
            consumer.seekToBeginning(Set.of(partition));
            long end = consumer
                    .endOffsets(Set.of(partition))
                    .get(partition);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
            while (consumer.position(partition) < end && System.nanoTime() < deadline) {
                consumer
                        .poll(Duration.ofMillis(200))
                        .forEach(records::add);
            }
        }
        return records;
    }

    /** The offset the group has committed for the topic: the next record it would read. Null if it has none. */
    public Long committedOffset(String group, String topic) {
        try {
            OffsetAndMetadata committed = admin()
                    .listConsumerGroupOffsets(group)
                    .partitionsToOffsetAndMetadata()
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .get(new TopicPartition(topic, 0));
            return committed == null ? null : committed.offset();
        }
        catch (Exception e) {
            throw new IllegalStateException("could not read the offsets of group " + group, e);
        }
    }

    /** The offset the next record sent to the topic will get. */
    public long endOffset(String topic) {
        TopicPartition partition = new TopicPartition(topic, 0);
        try {
            return admin()
                    .listOffsets(Map.of(partition, OffsetSpec.latest()))
                    .partitionResult(partition)
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .offset();
        }
        catch (Exception e) {
            throw new IllegalStateException("could not read the end offset of " + topic, e);
        }
    }

    public Set<String> topics() {
        try {
            return admin()
                    .listTopics()
                    .names()
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        }
        catch (Exception e) {
            throw new IllegalStateException("could not list the topics", e);
        }
    }

    public synchronized Admin admin() {
        if (admin == null) {
            admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers));
        }
        return admin;
    }

    private synchronized KafkaProducer<String, String> producer() {
        if (producer == null) {
            producer = new KafkaProducer<>(Map.of(
                    ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                    ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                    ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
        }
        return producer;
    }

    @Override
    public synchronized void close() {
        if (producer != null) {
            producer.close(Duration.ofSeconds(2));
        }
        if (admin != null) {
            admin.close(Duration.ofSeconds(2));
        }
    }
}
