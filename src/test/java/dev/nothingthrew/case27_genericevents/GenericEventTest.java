package dev.nothingthrew.case27_genericevents;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.PlainSpringTest;
import dev.nothingthrew.domain.Customer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;

@PlainSpringTest
class GenericEventTest {

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    Welcome welcome;

    @BeforeEach
    void reset() {
        welcome.clear();
    }

    // Not the customer listener, not the order listener: nobody.
    @Test
    void eventWithATypeParameterReachesNoListenerAtAll() {
        events.publishEvent(new EntityCreated<>(new Customer("Ada")));   // nothing throws

        assertThat(welcome.calls()).isEmpty();
    }

    @Test
    void eventThatTellsSpringItsTypeReachesTheListenerForThatType() {
        events.publishEvent(new TypedEntityCreated<>(new Customer("Ada")));

        assertThat(welcome.calls()).containsExactly("onTypedCustomer");
    }
}
