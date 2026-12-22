package dev.nothingthrew.case30_failingrecord.deadletter;

import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;

// The fix most people name. Deliberately not a @Configuration: a test adds it with @Import.
// Spring Boot hands a CommonErrorHandler bean to the listener container factory it configures.
public class DeadLetterTopic {

    @Bean
    DefaultErrorHandler errorHandlerThatPublishesToADeadLetterTopic(KafkaOperations<Object, Object> template) {
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template));   // to "<topic>-dlt"
    }
}
