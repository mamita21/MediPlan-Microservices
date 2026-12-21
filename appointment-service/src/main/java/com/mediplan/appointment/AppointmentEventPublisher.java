package com.mediplan.appointment;

import java.time.Instant;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class AppointmentEventPublisher {

    public static final String STREAM = "appointment-events";
    private static final Logger log = LoggerFactory.getLogger(AppointmentEventPublisher.class);

    private final StringRedisTemplate redisTemplate;

    public AppointmentEventPublisher(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    // Publie un événement dans le stream Redis (équivalent de XADD)
    public void publish(String type, Appointment appointment) {
        Map<String, String> event = Map.of(
                "type", type,
                "appointmentId", String.valueOf(appointment.id()),
                "patientName", String.valueOf(appointment.patientName()),
                "doctorName", String.valueOf(appointment.doctorName()),
                "dateTime", String.valueOf(appointment.dateTime()),
                "occurredAt", Instant.now().toString());
        try {
            redisTemplate.opsForStream().add(STREAM, event);
            log.info("Événement {} publié pour le rendez-vous {}", type, appointment.id());
        } catch (Exception e) {
            // Redis en panne : le rendez-vous reste valide, seul l'événement est perdu
            log.warn("Redis indisponible, événement {} non publié : {}", type, e.getMessage());
        }
    }
}