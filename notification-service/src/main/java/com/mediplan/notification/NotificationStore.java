package com.mediplan.notification;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

// Garde en mémoire les notifications « envoyées », pour pouvoir les consulter
@Component
public class NotificationStore {

    private final List<Notification> notifications = new CopyOnWriteArrayList<>();
    private final AtomicLong counter = new AtomicLong();

    public Notification add(String type, String message) {
        Notification notification = new Notification(
                counter.incrementAndGet(), type, message, Instant.now().toString());
        notifications.add(notification);
        return notification;
    }

    public List<Notification> findAll() {
        return notifications;
    }
}