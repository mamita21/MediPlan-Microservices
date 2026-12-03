package com.mediplan.appointment;

public record Appointment(Long id, String patientName, Long doctorId, String doctorName, String dateTime) {
}