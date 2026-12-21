package com.mediplan.notification;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

@Component
public class AppointmentEventListener implements StreamListener<String, MapRecord<String, String, String>> {

    private static final Logger log = LoggerFactory.getLogger(AppointmentEventListener.class);

    private final NotificationStore store;

    public AppointmentEventListener(NotificationStore store) {
        this.store = store;
    }

    @Override
    public void onMessage(MapRecord<String, String, String> record) {
        Map<String, String> event = record.getValue();
        String type = event.getOrDefault("type", "");

        String message = switch (type) {
            case "APPOINTMENT_CREATED" -> "Confirmation envoyée à " + event.get("patientName")
                    + " : rendez-vous avec " + event.get("doctorName") + " le " + event.get("dateTime");
            case "APPOINTMENT_CANCELLED" -> "Annulation envoyée à " + event.get("patientName")
                    + " : rendez-vous avec " + event.get("doctorName") + " du " + event.get("dateTime") + " annulé";
            default -> "Événement inconnu reçu : " + type;
        };

        Notification notification = store.add(type, message);
        log.info("Notification {} (événement Redis {}) : {}", notification.id(), record.getId(), message);
    }
}