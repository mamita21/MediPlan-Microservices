package com.mediplan.appointment;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class DoctorClient {

    private final RestClient restClient;

    public DoctorClient(@Value("${doctor.service.url}") String doctorServiceUrl) {
        this.restClient = RestClient.create(doctorServiceUrl);
    }

    // Renvoie le médecin s'il existe, sinon Optional.empty()
    // Lance une ResourceAccessException si doctor-service est injoignable
    
    public Optional<Doctor> findDoctor(Long id) {
        try {
            Doctor doctor = restClient.get()
                    .uri("/doctors/{id}", id)
                    .retrieve()
                    .body(Doctor.class);
            return Optional.ofNullable(doctor);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }
}