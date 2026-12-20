package com.promanage.service.notification;

import com.promanage.service.IEmailService;
import lombok.extern.slf4j.Slf4j;

/**
 * Delivers notifications via email using the existing {@link IEmailService}.
 * <p>
 * Email delivery is only attempted when the email service is available and a
 * user email can be resolved. Failures are logged and isolated from in-app
 * notification persistence.
 */
@Slf4j
public class EmailNotificationDeliveryChannel implements NotificationDeliveryChannel {

    private static final String CHANNEL_NAME = "EMAIL";

    private final IEmailService emailService;
    private final UserEmailResolver userEmailResolver;
    private final boolean enabled;

    /**
     * Functional interface for resolving a user ID to an email address.
     * Kept as a standalone interface to avoid pulling in the full user service.
     */
    @FunctionalInterface
    public interface UserEmailResolver {
        String resolve(Long userId);
    }

    public EmailNotificationDeliveryChannel(final IEmailService emailService,
                                            final UserEmailResolver userEmailResolver,
                                            final boolean enabled) {
        this.emailService = emailService;
        this.userEmailResolver = userEmailResolver;
        this.enabled = enabled;
    }

    @Override
    public String getChannelName() {
        return CHANNEL_NAME;
    }

    @Override
    public DeliveryResult deliver(final Long userId, final String title, final String content) {
        if (!enabled) {
            log.debug("Email delivery channel is disabled, skipping for userId={}", userId);
            return DeliveryResult.failure(CHANNEL_NAME, "Email channel disabled", 0);
        }

        final long start = System.currentTimeMillis();
        try {
            final String email = userEmailResolver.resolve(userId);
            if (email == null || email.isBlank()) {
                log.warn("No email address found for userId={}, skipping email delivery", userId);
                return DeliveryResult.failure(CHANNEL_NAME, "No email address for user " + userId, System.currentTimeMillis() - start);
            }

            emailService.sendHtmlEmail(email, title, content);
            final long duration = System.currentTimeMillis() - start;
            log.info("Email notification delivered to userId={}, duration={}ms", userId, duration);
            return DeliveryResult.success(CHANNEL_NAME, duration);
        } catch (Exception e) {
            final long duration = System.currentTimeMillis() - start;
            log.error("Email delivery failed for userId={}, error: {}", userId, e.getMessage(), e);
            return DeliveryResult.failure(CHANNEL_NAME, e.getMessage(), duration);
        }
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
