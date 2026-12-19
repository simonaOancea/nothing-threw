package dev.nothingthrew.case9_renames;

import dev.nothingthrew.case9_renames.Shipping.OrderShipped;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
public class NotifyCourier {

    private final SentNotifications notifications;

    NotifyCourier(SentNotifications notifications) {
        this.notifications = notifications;
    }

    // An id of its own: the stored rows no longer depend on the class, method or event names.
    @ApplicationModuleListener(id = "notify-courier-on-order-shipped")
    public void on(OrderShipped event) {
        notifications.add("Courier booked for order " + event.orderId());
    }
}
