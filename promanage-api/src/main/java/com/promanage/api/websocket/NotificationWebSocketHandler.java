package com.promanage.api.websocket;

import lombok.extern.slf4j.Slf4j;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.websocket.WebSocketMessage;
import com.promanage.api.websocket.WebSocketSessionManager.WebSocketSessionInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;

import java.util.List;
import com.promanage.service.IAuthService;
/**
 * 通知WebSocket处理器
 */
@Component
@Slf4j
public class NotificationWebSocketHandler implements WebSocketHandler {


    private final ObjectMapper objectMapper;
    private final WebSocketSessionManager sessionManager;
    private final IAuthService authService;

    public NotificationWebSocketHandler(final ObjectMapper objectMapper, final WebSocketSessionManager sessionManager, final IAuthService authService) {
        this.objectMapper = objectMapper;
        this.sessionManager = sessionManager;
        this.authService = authService;
    }

    @Override
    public void afterConnectionEstablished(final WebSocketSession session) throws Exception {
        // 从会话属性中获取用户ID
        final Long userId = getUserIdFromSession(session);
        if (userId != null) {
            // 创建会话处理器
            final WebSocketSessionHandler handler = new DefaultWebSocketSessionHandler(session, objectMapper);
            
            // 添加到会话管理器
            sessionManager.addUserSession(userId, session.getId(), handler);
            
            log.info("用户 {} 建立WebSocket连接, 会话ID: {}", userId, session.getId());
            
            // 发送连接成功消息
            handler.sendMessage(WebSocketMessage.system("连接成功", "WebSocket连接已建立"));
        } else {
            log.warn("无法从会话中获取用户ID, 关闭连接");
            session.close();
        }
    }

    @Override
    public void handleMessage(final WebSocketSession session, final org.springframework.web.socket.WebSocketMessage<?> message) throws Exception {
        final String sessionId = session.getId();
        try {
            final String payload = message.getPayload().toString();
            log.debug("收到会话 {} 的消息: {}", sessionId, payload);
            
            // 处理心跳消息
            if ("heartbeat".equals(payload)) {
                sessionManager.updateHeartbeat(sessionId);
                // 通过sessionId找到对应的userId
                Long userId = null;
                for (final Long onlineUserId : sessionManager.getOnlineUserIds()) {
                    final WebSocketSessionInfo sessionInfo = sessionManager.getUserSessionInfo(onlineUserId);
                    if (sessionInfo != null && sessionId.equals(sessionInfo.getSessionId())) {
                        userId = onlineUserId;
                        break;
                    }
                }
                
                if (userId != null) {
                    final WebSocketSessionInfo sessionInfo = sessionManager.getUserSessionInfo(userId);
                    if (sessionInfo != null) {
                        sessionInfo.getHandler().sendMessage(WebSocketMessage.heartbeat());
                    }
                }
            }
            
            // 这里可以处理其他类型的客户端消息
            
        } catch (Exception e) {
            log.error("处理WebSocket消息失败, 会话ID: {}, 错误: {}", sessionId, e.getMessage(), e);
        }
    }

    @Override
    public void handleTransportError(final WebSocketSession session, final Throwable exception) throws Exception {
        final String sessionId = session.getId();
        log.error("WebSocket传输错误, 会话ID: {}, 错误: {}", 
                sessionId, exception.getMessage(), exception);
        
        // 清理会话
        sessionManager.removeUserSession(sessionId);
    }

    @Override
    public void afterConnectionClosed(final WebSocketSession session, final CloseStatus closeStatus) throws Exception {
        final String sessionId = session.getId();
        log.info("会话 {} 关闭WebSocket连接, 状态: {}", 
                sessionId, closeStatus);
        
        // 清理会话
        sessionManager.removeUserSession(sessionId);
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }

    /**
     * 向指定用户发送消息
     */
    public boolean sendMessageToUser(final Long userId, final WebSocketMessage message) {
        return sessionManager.sendMessageToUser(userId, message);
    }

    /**
     * 向所有用户广播消息
     */
    public void broadcastMessage(final WebSocketMessage message) {
        sessionManager.broadcastMessage(message);
    }

    /**
     * 检查用户是否在线
     */
    public boolean isUserOnline(final Long userId) {
        return sessionManager.isUserOnline(userId);
    }

    /**
     * 获取在线用户数量
     */
    public int getOnlineUserCount() {
        return sessionManager.getOnlineUserCount();
    }

    /**
     * 从会话中获取用户ID
     */
    private Long getUserIdFromSession(final WebSocketSession session) {
        try {
            // 1. 尝试从 Sec-WebSocket-Protocol 获取 token (推荐方式)
            final List<String> protocols = session.getHandshakeHeaders().get("Sec-WebSocket-Protocol");
            if (protocols != null && !protocols.isEmpty()) {
            // 协议格式通常是: promanage-auth, <token>
            // 我们在前端发送的是: ['promanage-auth', token]
            // 浏览器可能会将其合并为逗号分隔的字符串
            for (final String protocolHeader : protocols) {
                final String[] parts = protocolHeader.split(",");
                for (final String part : parts) {
                    final String trimmedPart = part.trim();
                    if (!"promanage-auth".equals(trimmedPart) && isValidActiveToken(trimmedPart)) {
                        return authService.extractUserId(trimmedPart);
                    }
                }
            }
            }

            // 2. 备选方案: 从查询参数中获取 (旧方式，为了向后兼容)
            final String query = session.getUri().getQuery();
            if (query != null) {
                final String[] params = query.split("&");
                for (final String param : params) {
                    if (param.startsWith("token=")) {
                        final String token = param.substring(6);
                        if (isValidActiveToken(token)) {
                            return authService.extractUserId(token);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("从会话获取用户ID失败: {}", e.getMessage(), e);
        }
        return null;
    }

    /**
     * #4 修复: WebSocket 握手认证与 HTTP 路径（JwtAuthenticationFilter）对齐——
     * 除验签外还须检查黑名单，已登出/被挤退的 token 不允许建立连接接收通知流。
     */
    private boolean isValidActiveToken(final String token) {
        return authService.isTokenValid(token) && !authService.isTokenBlacklisted(token);
    }
}