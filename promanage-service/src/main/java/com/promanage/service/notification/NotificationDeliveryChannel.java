package com.promanage.service.notification;

/**
 * Abstraction for external notification delivery channels.
 * Implementations deliver notifications via specific transports (email, webhook, etc.).
 * <p>
 * Delivery channels are expected to be fire-and-forget from the caller's perspective:
 * failures must not propagate or block in-app notification persistence.
 */
public interface NotificationDeliveryChannel {

    /**
     * @return the channel identifier (e.g. "EMAIL", "WEBHOOK")
     */
    String getChannelName();

    /**
     * Deliver a notification to the specified recipient.
     *
     * @param userId  the target user ID
     * @param title   notification title
     * @param content notification body
     * @return a {@link DeliveryResult} capturing the outcome
     */
    DeliveryResult deliver(Long userId, String title, String content);

    /**
     * Whether this channel is enabled and ready to deliver.
     * Useful for graceful degradation when external services are not configured.
     *
     * @return true if the channel can attempt delivery
     */
    boolean isEnabled();
}
