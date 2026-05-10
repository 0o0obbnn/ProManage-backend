package com.promanage.api.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;

import static org.mockito.Mockito.*;

class NotificationWebSocketHandlerTest {

    private NotificationWebSocketHandler handler;
    private JwtTokenProvider jwtTokenProvider;
    private WebSocketSessionManager sessionManager;
    private WebSocketSession session;
    private HttpHeaders handshakeHeaders;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = mock(JwtTokenProvider.class);
        sessionManager = mock(WebSocketSessionManager.class);
        handler = new NotificationWebSocketHandler(new ObjectMapper(), sessionManager, jwtTokenProvider);
        
        session = mock(WebSocketSession.class);
        handshakeHeaders = new HttpHeaders();
        when(session.getHandshakeHeaders()).thenReturn(handshakeHeaders);
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws"));
    }

    @Test
    void whenValidSubProtocol_thenAcceptConnection() throws Exception {
        String token = "valid-token";
        handshakeHeaders.set("Sec-WebSocket-Protocol", "promanage-auth, " + token);
        
        when(jwtTokenProvider.validateToken(token)).thenReturn(true);
        when(jwtTokenProvider.getUserIdFromToken(token)).thenReturn(1L);
        when(session.getId()).thenReturn("session-1");

        handler.afterConnectionEstablished(session);

        verify(sessionManager).addUserSession(eq(1L), eq("session-1"), any());
        verify(session, never()).close();
    }

    @Test
    void whenInvalidSubProtocol_thenRejectConnection() throws Exception {
        String token = "invalid-token";
        handshakeHeaders.set("Sec-WebSocket-Protocol", "promanage-auth, " + token);
        
        when(jwtTokenProvider.validateToken(token)).thenReturn(false);

        handler.afterConnectionEstablished(session);

        verify(sessionManager, never()).addUserSession(anyLong(), anyString(), any());
        verify(session).close();
    }

    @Test
    void whenValidQueryParam_thenAcceptConnection() throws Exception {
        String token = "valid-token";
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws?token=" + token));
        
        when(jwtTokenProvider.validateToken(token)).thenReturn(true);
        when(jwtTokenProvider.getUserIdFromToken(token)).thenReturn(1L);
        when(session.getId()).thenReturn("session-1");

        handler.afterConnectionEstablished(session);

        verify(sessionManager).addUserSession(eq(1L), eq("session-1"), any());
    }

    @Test
    void whenNoToken_thenRejectConnection() throws Exception {
        handler.afterConnectionEstablished(session);

        verify(sessionManager, never()).addUserSession(anyLong(), anyString(), any());
        verify(session).close();
    }
}
