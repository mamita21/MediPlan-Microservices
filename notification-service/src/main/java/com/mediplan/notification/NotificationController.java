package com.mediplan.notification;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificationController {

    private final NotificationStore store;

    public NotificationController(NotificationStore store) {
        this.store = store;
    }

    @GetMapping("/")
    public String home() {
        return "notification-service is running";
    }

    @GetMapping("/notifications")
    public List<Notification> getAll() {
        return store.findAll();
    }
}