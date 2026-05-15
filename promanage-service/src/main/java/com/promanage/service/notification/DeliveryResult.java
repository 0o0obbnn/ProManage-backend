package com.promanage.service.notification;

/**
 * Result of an external notification delivery attempt.
 * Immutable record capturing success/failure status and optional metadata.
 */
public record DeliveryResult(
        boolean success,
        String channel,
        String message,
        long durationMs
) {
    public static DeliveryResult success(String channel, long durationMs) {
        return new DeliveryResult(true, channel, "Delivered", durationMs);
    }

    public static DeliveryResult success(String channel, String message, long durationMs) {
        return new DeliveryResult(true, channel, message, durationMs);
    }

    public static DeliveryResult failure(String channel, String errorMessage, long durationMs) {
        return new DeliveryResult(false, channel, errorMessage, durationMs);
    }
}
