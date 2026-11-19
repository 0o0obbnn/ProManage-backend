package com.promanage.api.config;

import com.promanage.api.websocket.NotificationWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置类
 * <p>
 * 配置WebSocket端点，包括：
 * - 允许的源（CORS）
 * - 子协议支持
 * </p>
 *
 * @author ProManage Team
 * @since 2026-05-09
 */
@Slf4j
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final NotificationWebSocketHandler notificationWebSocketHandler;

    @Value("${promanage.security.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Override
    public void registerWebSocketHandlers(final WebSocketHandlerRegistry registry) {
        registry.addHandler(notificationWebSocketHandler, "/ws/notifications")
                // 限制允许的源（不再使用 "*"）
                .setAllowedOrigins(allowedOrigins);

        log.info("WebSocket endpoint registered at /ws/notifications");
        log.debug("Allowed origins: {}", (Object) allowedOrigins);
    }
}