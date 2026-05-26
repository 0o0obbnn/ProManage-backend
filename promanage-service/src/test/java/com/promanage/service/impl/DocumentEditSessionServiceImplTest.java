package com.promanage.service.impl;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.HeartbeatEditSessionRequest;
import com.promanage.service.dto.request.StartEditSessionRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentEditSession;
import com.promanage.service.mapper.DocumentEditSessionMapper;
import com.promanage.service.mapper.DocumentMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentEditSessionServiceImplTest {

    @Mock
    private DocumentEditSessionMapper editSessionMapper;

    @Mock
    private DocumentMapper documentMapper;

    private DocumentEditSessionServiceImpl service;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("test");
        TableInfoHelper.initTableInfo(assistant, DocumentEditSession.class);
        service = new DocumentEditSessionServiceImpl(editSessionMapper, documentMapper);
    }

    @Test
    @DisplayName("startSession creates active session with document version")
    void startSession_createsActiveSession() {
        Document doc = new Document();
        doc.setId(1L);
        doc.setProjectId(10L);
        doc.setVersion(5L);
        doc.setDeleted(false);
        when(documentMapper.selectById(1L)).thenReturn(doc);

        StartEditSessionRequest request = new StartEditSessionRequest();
        request.setProjectId(10L);

        var response = service.startSession(1L, request, 100L);

        assertThat(response.getDocumentId()).isEqualTo(1L);
        assertThat(response.getEditorId()).isEqualTo(100L);
        assertThat(response.getStatus()).isEqualTo("ACTIVE");
        assertThat(response.getBaseVersion()).isEqualTo(5L);
        assertThat(response.getHasConflict()).isFalse();
        assertThat(response.getSessionId()).isNotBlank();

        verify(editSessionMapper).insert(any(DocumentEditSession.class));
    }

    @Test
    @DisplayName("startSession closes existing active session for same editor")
    void startSession_closesExistingSession() {
        Document doc = new Document();
        doc.setId(1L);
        doc.setProjectId(10L);
        doc.setVersion(1L);
        doc.setDeleted(false);
        when(documentMapper.selectById(1L)).thenReturn(doc);

        service.startSession(1L, new StartEditSessionRequest(), 100L);

        verify(editSessionMapper).update(any());
        verify(editSessionMapper).insert(any(DocumentEditSession.class));
    }

    @Test
    @DisplayName("startSession throws when document not found")
    void startSession_documentNotFound_throws() {
        when(documentMapper.selectById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.startSession(1L, new StartEditSessionRequest(), 100L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文档不存在");
    }

    @Test
    @DisplayName("heartbeat updates heartbeat time and detects no conflict when version matches")
    void heartbeat_versionMatches_noConflict() {
        DocumentEditSession session = activeSession("sess-1", 1L, 100L);
        when(editSessionMapper.findBySessionId("sess-1")).thenReturn(session);

        Document doc = new Document();
        doc.setId(1L);
        doc.setVersion(3L);
        when(documentMapper.selectById(1L)).thenReturn(doc);

        HeartbeatEditSessionRequest request = new HeartbeatEditSessionRequest();
        request.setClientVersion(3L);

        var response = service.heartbeat("sess-1", request, 100L);

        assertThat(response.getHasConflict()).isFalse();
        assertThat(response.getCurrentVersion()).isEqualTo(3L);
        verify(editSessionMapper).updateById(any(DocumentEditSession.class));
    }

    @Test
    @DisplayName("heartbeat detects conflict when version differs")
    void heartbeat_versionDiffers_detectsConflict() {
        DocumentEditSession session = activeSession("sess-1", 1L, 100L);
        when(editSessionMapper.findBySessionId("sess-1")).thenReturn(session);

        Document doc = new Document();
        doc.setId(1L);
        doc.setVersion(5L);
        when(documentMapper.selectById(1L)).thenReturn(doc);

        HeartbeatEditSessionRequest request = new HeartbeatEditSessionRequest();
        request.setClientVersion(3L);

        var response = service.heartbeat("sess-1", request, 100L);

        assertThat(response.getHasConflict()).isTrue();
    }

    @Test
    @DisplayName("heartbeat throws when session expired")
    void heartbeat_expiredSession_throws() {
        DocumentEditSession session = activeSession("sess-1", 1L, 100L);
        session.setLastHeartbeatAt(LocalDateTime.now().minusMinutes(10));
        when(editSessionMapper.findBySessionId("sess-1")).thenReturn(session);

        assertThatThrownBy(() -> service.heartbeat("sess-1", new HeartbeatEditSessionRequest(), 100L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已过期");
    }

    @Test
    @DisplayName("heartbeat throws when editor mismatches")
    void heartbeat_wrongEditor_throws() {
        DocumentEditSession session = activeSession("sess-1", 1L, 100L);
        when(editSessionMapper.findBySessionId("sess-1")).thenReturn(session);

        assertThatThrownBy(() -> service.heartbeat("sess-1", new HeartbeatEditSessionRequest(), 999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权");
    }

    @Test
    @DisplayName("closeSession sets status to CLOSED")
    void closeSession_setsClosed() {
        DocumentEditSession session = activeSession("sess-1", 1L, 100L);
        when(editSessionMapper.findBySessionId("sess-1")).thenReturn(session);

        var response = service.closeSession("sess-1", 100L);

        assertThat(response.getStatus()).isEqualTo("CLOSED");
        assertThat(response.getEndedAt()).isNotNull();
        verify(editSessionMapper).updateById(any(DocumentEditSession.class));
    }

    @Test
    @DisplayName("listActiveSessions filters expired sessions")
    void listActiveSessions_filtersExpired() {
        DocumentEditSession active = activeSession("sess-1", 1L, 100L);
        DocumentEditSession expired = activeSession("sess-2", 1L, 200L);
        expired.setLastHeartbeatAt(LocalDateTime.now().minusMinutes(10));

        when(editSessionMapper.findActiveByDocumentId(1L)).thenReturn(List.of(active, expired));

        var result = service.listActiveSessions(1L, 100L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSessionId()).isEqualTo("sess-1");
    }

    private DocumentEditSession activeSession(String sessionId, Long documentId, Long editorId) {
        DocumentEditSession s = new DocumentEditSession();
        s.setSessionId(sessionId);
        s.setDocumentId(documentId);
        s.setEditorId(editorId);
        s.setStatus("ACTIVE");
        s.setBaseVersion(1L);
        s.setCurrentVersion(1L);
        s.setHasConflict(false);
        s.setLastHeartbeatAt(LocalDateTime.now());
        s.setStartedAt(LocalDateTime.now());
        s.setDeleted(false);
        return s;
    }
}
