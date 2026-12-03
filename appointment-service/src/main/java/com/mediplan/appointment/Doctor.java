package com.mediplan.appointment;

// Représente un médecin tel que renvoyé par doctor-service

public record Doctor(Long id, String nom, String specialite) {
}