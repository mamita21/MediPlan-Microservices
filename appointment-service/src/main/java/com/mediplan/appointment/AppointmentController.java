package com.mediplan.appointment;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;

@RestController
public class AppointmentController {

    // Stockage en mémoire pour l'instant (PostgreSQL viendra plus tard)
    private final Map<Long, Appointment> appointments = new ConcurrentSkipListMap<>();
    private final AtomicLong idCounter = new AtomicLong();
    private final DoctorClient doctorClient;
    private final AppointmentEventPublisher eventPublisher;

    public AppointmentController(DoctorClient doctorClient, AppointmentEventPublisher eventPublisher) {
        this.doctorClient = doctorClient;
        this.eventPublisher = eventPublisher;
    }

    @GetMapping("/")
    public String home() {
        return "appointment-service is running";
    }

    @GetMapping("/appointments")
    public Collection<Appointment> getAll() {
        return appointments.values();
    }

    @GetMapping("/appointments/{id}")
    public ResponseEntity<Appointment> getById(@PathVariable Long id) {
        Appointment appointment = appointments.get(id);
        if (appointment == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(appointment);
    }

    @PostMapping("/appointments")
    public ResponseEntity<?> create(@RequestBody Appointment request) {
       if (request.doctorId() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "doctorId est obligatoire"));
        }

        // Appel à doctor-service pour vérifier que le médecin existe
        Optional<Doctor> doctor;
        try {
            doctor = doctorClient.findDoctor(request.doctorId());
        } catch (ResourceAccessException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "doctor-service est indisponible"));
        }

        if (doctor.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Médecin introuvable : id " + request.doctorId()));
        }

        Appointment saved = new Appointment(idCounter.incrementAndGet(),
                request.patientName(), request.doctorId(), doctor.get().nom(), request.dateTime());
        appointments.put(saved.id(), saved);

        // Événement asynchrone (Redis) : on n'attend pas notification-service
        eventPublisher.publish("APPOINTMENT_CREATED", saved);
        
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @DeleteMapping("/appointments/{id}")
    public ResponseEntity<Void> cancel(@PathVariable Long id) {
        if (appointments.remove(id) == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }
}