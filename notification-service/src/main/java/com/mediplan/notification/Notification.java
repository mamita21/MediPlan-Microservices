package com.mediplan.notification;

public record Notification(Long id, String type, String message, String receivedAt) {
}