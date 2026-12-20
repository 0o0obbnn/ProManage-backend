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
    public static DeliveryResult success(final String channel, final long durationMs) {
        return new DeliveryResult(true, channel, "Delivered", durationMs);
    }

    public static DeliveryResult success(final String channel, final String message, final long durationMs) {
        return new DeliveryResult(true, channel, message, durationMs);
    }

    public static DeliveryResult failure(final String channel, final String errorMessage, final long durationMs) {
        return new DeliveryResult(false, channel, errorMessage, durationMs);
    }
}
