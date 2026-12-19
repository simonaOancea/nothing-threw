package dev.nothingthrew.case9_renames;

import dev.nothingthrew.case9_renames.Shipping.OrderShipped;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
public class NotifyCustomer {

    private final SentNotifications notifications;

    NotifyCustomer(SentNotifications notifications) {
        this.notifications = notifications;
    }

    // In the previous version of this code, this method was called onOrderShipped.
    @ApplicationModuleListener
    public void on(OrderShipped event) {
        notifications.add("Order " + event.orderId() + " shipped, tracking code " + event.trackingCode());
    }
}
