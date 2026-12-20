package com.promanage.api.websocket;

import lombok.extern.slf4j.Slf4j;
import com.promanage.common.websocket.WebSocketMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * WebSocket会话管理器
 */
@Component
@Slf4j
public class WebSocketSessionManager {
    

    // 存储用户ID和WebSocket会话的映射
    private final Map<Long, WebSocketSessionInfo> userSessions = new ConcurrentHashMap<>();
    
    // 存储WebSocket会话和用户ID的映射
    private final Map<String, Long> sessionUsers = new ConcurrentHashMap<>();
    
    // 定时任务执行器，用于清理过期会话
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    
    public WebSocketSessionManager() {
        // 每5分钟清理一次过期会话
        scheduler.scheduleAtFixedRate(this::cleanExpiredSessions, 5, 5, TimeUnit.MINUTES);
    }

    /**
     * 添加用户会话
     */
    public void addUserSession(final Long userId, final String sessionId, final WebSocketSessionHandler handler) {
        final WebSocketSessionInfo sessionInfo = WebSocketSessionInfo.builder()
                .userId(userId)
                .sessionId(sessionId)
                .handler(handler)
                .connectTime(System.currentTimeMillis())
                .lastHeartbeat(System.currentTimeMillis())
                .build();
        
        userSessions.put(userId, sessionInfo);
        sessionUsers.put(sessionId, userId);
        
        log.info("用户 {} 建立WebSocket连接, 会话ID: {}", userId, sessionId);
    }

    /**
     * 移除用户会话
     */
    public void removeUserSession(final String sessionId) {
        final Long userId = sessionUsers.remove(sessionId);
        if (userId != null) {
            userSessions.remove(userId);
            log.info("用户 {} 断开WebSocket连接, 会话ID: {}", userId, sessionId);
        }
    }

    /**
     * 更新心跳时间
     */
    public void updateHeartbeat(final String sessionId) {
        final Long userId = sessionUsers.get(sessionId);
        if (userId != null) {
            final WebSocketSessionInfo sessionInfo = userSessions.get(userId);
            if (sessionInfo != null) {
                sessionInfo.setLastHeartbeat(System.currentTimeMillis());
            }
        }
    }

    /**
     * 向指定用户发送消息
     */
    public boolean sendMessageToUser(final Long userId, final WebSocketMessage message) {
        final WebSocketSessionInfo sessionInfo = userSessions.get(userId);
        if (sessionInfo != null && sessionInfo.getHandler().isActive()) {
            return sessionInfo.getHandler().sendMessage(message);
        }
        log.debug("用户 {} 没有活跃的WebSocket连接", userId);
        return false;
    }

    /**
     * 向多个用户发送消息
     */
    public void sendMessageToUsers(final Collection<Long> userIds, final WebSocketMessage message) {
        userIds.forEach(userId -> sendMessageToUser(userId, message));
    }

    /**
     * 向所有用户广播消息
     */
    public void broadcastMessage(final WebSocketMessage message) {
        userSessions.values().forEach(sessionInfo -> {
            if (sessionInfo.getHandler().isActive()) {
                sessionInfo.getHandler().sendMessage(message);
            }
        });
    }

    /**
     * 检查用户是否在线
     */
    public boolean isUserOnline(final Long userId) {
        final WebSocketSessionInfo sessionInfo = userSessions.get(userId);
        return sessionInfo != null && sessionInfo.getHandler().isActive();
    }

    /**
     * 获取在线用户数量
     */
    public int getOnlineUserCount() {
        return (int) userSessions.values().stream()
                .filter(sessionInfo -> sessionInfo.getHandler().isActive())
                .count();
    }

    /**
     * 获取所有在线用户ID
     */
    public Set<Long> getOnlineUserIds() {
        final Set<Long> onlineUsers = new HashSet<>();
        userSessions.values().forEach(sessionInfo -> {
            if (sessionInfo.getHandler().isActive()) {
                onlineUsers.add(sessionInfo.getUserId());
            }
        });
        return onlineUsers;
    }

    /**
     * 获取用户会话信息
     */
    public WebSocketSessionInfo getUserSessionInfo(final Long userId) {
        return userSessions.get(userId);
    }

    /**
     * 清理过期会话
     */
    private void cleanExpiredSessions() {
        final long currentTime = System.currentTimeMillis();
        final long expireTime = 10 * 60 * 1000; // 10分钟超时
        
        final List<Long> expiredUsers = new ArrayList<>();
        userSessions.values().forEach(sessionInfo -> {
            if (currentTime - sessionInfo.getLastHeartbeat() > expireTime) {
                expiredUsers.add(sessionInfo.getUserId());
            }
        });
        
        expiredUsers.forEach(userId -> {
            final WebSocketSessionInfo sessionInfo = userSessions.get(userId);
            if (sessionInfo != null) {
                log.info("清理过期会话, 用户: {}, 会话ID: {}", 
                        userId, sessionInfo.getSessionId());
                sessionUsers.remove(sessionInfo.getSessionId());
                userSessions.remove(userId);
                sessionInfo.getHandler().close();
            }
        });
        
        if (!expiredUsers.isEmpty()) {
            log.info("清理了 {} 个过期会话", expiredUsers.size());
        }
    }

    /**
     * 关闭所有会话
     */
    public void closeAllSessions() {
        userSessions.values().forEach(sessionInfo -> {
            try {
                sessionInfo.getHandler().close();
            } catch (Exception e) {
                log.error("关闭WebSocket会话失败: {}", e.getMessage(), e);
            }
        });
        userSessions.clear();
        sessionUsers.clear();
        scheduler.shutdown();
    }

    /**
     * WebSocket会话信息
     */
    public static class WebSocketSessionInfo {
        private Long userId;
        private String sessionId;
        private WebSocketSessionHandler handler;
        private long connectTime;
        private long lastHeartbeat;
        
        // Getter方法
        public Long getUserId() { return userId; }
        public String getSessionId() { return sessionId; }
        public WebSocketSessionHandler getHandler() { return handler; }
        public long getConnectTime() { return connectTime; }
        public long getLastHeartbeat() { return lastHeartbeat; }
        
        // Setter方法
        public void setUserId(final Long userId) { this.userId = userId; }
        public void setSessionId(final String sessionId) { this.sessionId = sessionId; }
        public void setHandler(final WebSocketSessionHandler handler) { this.handler = handler; }
        public void setConnectTime(final long connectTime) { this.connectTime = connectTime; }
        public void setLastHeartbeat(final long lastHeartbeat) { this.lastHeartbeat = lastHeartbeat; }
        
        // Builder模式
        public static Builder builder() {
            return new Builder();
        }
        
        public static class Builder {
            private Long userId;
            private String sessionId;
            private WebSocketSessionHandler handler;
            private long connectTime;
            private long lastHeartbeat;
            
            public Builder userId(final Long userId) { this.userId = userId; return this; }
            public Builder sessionId(final String sessionId) { this.sessionId = sessionId; return this; }
            public Builder handler(final WebSocketSessionHandler handler) { this.handler = handler; return this; }
            public Builder connectTime(final long connectTime) { this.connectTime = connectTime; return this; }
            public Builder lastHeartbeat(final long lastHeartbeat) { this.lastHeartbeat = lastHeartbeat; return this; }
            
            public WebSocketSessionInfo build() {
                final WebSocketSessionInfo info = new WebSocketSessionInfo();
                info.userId = this.userId;
                info.sessionId = this.sessionId;
                info.handler = this.handler;
                info.connectTime = this.connectTime;
                info.lastHeartbeat = this.lastHeartbeat;
                return info;
            }
        }
        
        // 无参构造器
        public WebSocketSessionInfo() {}
        
        // 全参构造器
        public WebSocketSessionInfo(final Long userId, final String sessionId, final WebSocketSessionHandler handler, final long connectTime, final long lastHeartbeat) {
            this.userId = userId;
            this.sessionId = sessionId;
            this.handler = handler;
            this.connectTime = connectTime;
            this.lastHeartbeat = lastHeartbeat;
        }
    }
}