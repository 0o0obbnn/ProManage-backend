package com.promanage.service.impl;

import com.promanage.service.INotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "promanage.notification.digest",
        name = "scheduled-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class NotificationDigestScheduler {

    private final INotificationService notificationService;

    @Scheduled(fixedDelayString = "${promanage.notification.digest.dispatch-interval-ms:60000}",
            initialDelayString = "${promanage.notification.digest.initial-delay-ms:60000}")
    public void dispatchDigestNotifications() {
        notificationService.dispatchDigestNotificationsNow();
    }
}
