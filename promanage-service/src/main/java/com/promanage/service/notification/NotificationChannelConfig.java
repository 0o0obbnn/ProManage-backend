package com.promanage.service.notification;

import com.promanage.common.entity.User;
import com.promanage.service.IEmailService;
import com.promanage.service.mapper.UserMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring configuration that registers external notification delivery channels
 * as beans so that {@code NotificationServiceImpl} can discover them via
 * {@code List<NotificationDeliveryChannel>} injection.
 *
 * <p>Each channel's constructor requires a resolver functional interface and
 * an {@code enabled} flag, preventing {@code @Component} auto-detection.
 * Explicit {@code @Bean} methods bridge this gap.</p>
 */
@Configuration
public class NotificationChannelConfig {

    @Bean
    @ConditionalOnProperty(name = "promanage.notification.email.enabled", havingValue = "true", matchIfMissing = true)
    public EmailNotificationDeliveryChannel emailNotificationDeliveryChannel(
            final IEmailService emailService,
            final UserMapper userMapper) {
        return new EmailNotificationDeliveryChannel(
                emailService,
                userId -> {
                    final User user = userMapper.selectById(userId);
                    return user != null ? user.getEmail() : null;
                },
                true
        );
    }

    @Bean
    @ConditionalOnProperty(name = "promanage.notification.slack.enabled", havingValue = "true", matchIfMissing = true)
    public SlackNotificationDeliveryChannel slackNotificationDeliveryChannel() {
        return new SlackNotificationDeliveryChannel(userId -> null, true);
    }

    @Bean
    @ConditionalOnProperty(name = "promanage.notification.teams.enabled", havingValue = "true", matchIfMissing = true)
    public TeamsNotificationDeliveryChannel teamsNotificationDeliveryChannel() {
        return new TeamsNotificationDeliveryChannel(userId -> null, true);
    }

    @Bean
    @ConditionalOnProperty(name = "promanage.notification.webhook.enabled", havingValue = "true", matchIfMissing = true)
    public WebhookNotificationDeliveryChannel webhookNotificationDeliveryChannel() {
        return new WebhookNotificationDeliveryChannel(userId -> null, true);
    }
}
