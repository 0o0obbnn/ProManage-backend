package com.promanage.service.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Delivers notifications via Microsoft Teams incoming webhook.
 * <p>
 * Uses a configurable timeout and isolates failures so they never prevent
 * in-app notification persistence. Webhook URLs are resolved per-user via
 * a pluggable resolver, enabling per-rule webhook configuration.
 */
@Slf4j
public class TeamsNotificationDeliveryChannel implements NotificationDeliveryChannel {

    private static final String CHANNEL_NAME = "TEAMS";
    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 3000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 5000;

    private final RestTemplate restTemplate;
    private final WebhookUrlResolver webhookUrlResolver;
    private final boolean enabled;

    /**
     * Functional interface for resolving a user ID to a Teams webhook URL.
     */
    @FunctionalInterface
    public interface WebhookUrlResolver {
        String resolve(Long userId);
    }

    public TeamsNotificationDeliveryChannel(WebhookUrlResolver webhookUrlResolver,
                                            boolean enabled) {
        this.webhookUrlResolver = webhookUrlResolver;
        this.enabled = enabled;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(DEFAULT_CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(DEFAULT_READ_TIMEOUT_MS);
        this.restTemplate = new RestTemplate(factory);
    }

    /**
     * Constructor for testing: allows injecting a custom RestTemplate.
     */
    public TeamsNotificationDeliveryChannel(RestTemplate restTemplate,
                                            WebhookUrlResolver webhookUrlResolver,
                                            boolean enabled) {
        this.restTemplate = restTemplate;
        this.webhookUrlResolver = webhookUrlResolver;
        this.enabled = enabled;
    }

    @Override
    public String getChannelName() {
        return CHANNEL_NAME;
    }

    @Override
    public DeliveryResult deliver(Long userId, String title, String content) {
        if (!enabled) {
            log.debug("Teams delivery channel is disabled, skipping for userId={}", userId);
            return DeliveryResult.failure(CHANNEL_NAME, "Teams channel disabled", 0);
        }

        long start = System.currentTimeMillis();
        try {
            String url = webhookUrlResolver.resolve(userId);
            if (url == null || url.isBlank()) {
                log.debug("No Teams webhook URL configured for userId={}, skipping Teams delivery", userId);
                return DeliveryResult.failure(CHANNEL_NAME, "No Teams webhook URL for user " + userId, System.currentTimeMillis() - start);
            }

            Map<String, Object> payload = Map.of(
                    "@type", "MessageCard",
                    "@context", "https://schema.org/extensions",
                    "summary", title,
                    "sections", java.util.List.of(
                            Map.of(
                                    "activityTitle", title,
                                    "activitySubtitle", content,
                                    "markdown", true
                            )
                    )
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

            restTemplate.postForEntity(url, entity, String.class);

            long duration = System.currentTimeMillis() - start;
            log.info("Teams notification delivered for userId={}, url={}, duration={}ms", userId, url, duration);
            return DeliveryResult.success(CHANNEL_NAME, duration);
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - start;
            log.error("Teams delivery failed for userId={}, error: {}", userId, e.getMessage(), e);
            return DeliveryResult.failure(CHANNEL_NAME, e.getMessage(), duration);
        }
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
