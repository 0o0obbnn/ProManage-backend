package com.promanage.service.impl;

import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentAccessLog;
import com.promanage.service.mapper.DocumentAccessLogMapper;
import com.promanage.service.mapper.DocumentMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@DisplayName("DocumentAccessLogServiceImpl 单元测试")
class DocumentAccessLogServiceImplTest {

    @Mock
    private DocumentAccessLogMapper documentAccessLogMapper;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private DocumentAccessLogServiceImpl documentAccessLogService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @DisplayName("recordAccess - 正常记录访问日志")
    void recordAccess_validInput_insertsLog() {
        when(documentAccessLogMapper.insert(any(DocumentAccessLog.class))).thenReturn(1);

        documentAccessLogService.recordAccess(1L, 100L, "VIEW");

        verify(documentAccessLogMapper, times(1)).insert(any(DocumentAccessLog.class));
    }

    @Test
    @DisplayName("recordAccess - userId为null时不记录")
    void recordAccess_nullUserId_skipsInsert() {
        documentAccessLogService.recordAccess(null, 100L, "VIEW");
        verify(documentAccessLogMapper, never()).insert(any(DocumentAccessLog.class));
    }

    @Test
    @DisplayName("recordAccess - documentId为null时不记录")
    void recordAccess_nullDocumentId_skipsInsert() {
        documentAccessLogService.recordAccess(1L, null, "VIEW");
        verify(documentAccessLogMapper, never()).insert(any(DocumentAccessLog.class));
    }

    @Test
    @DisplayName("getRecentAccessedDocuments - 正常返回最近访问的文档")
    void getRecentAccessedDocuments_withHistory_returnsDocuments() {
        when(documentAccessLogMapper.findRecentAccessedDocumentIds(1L, 10))
                .thenReturn(Arrays.asList(100L, 101L, 102L));

        Document doc1 = new Document();
        doc1.setId(100L);
        doc1.setTitle("Document A");
        doc1.setDeleted(false);

        Document doc2 = new Document();
        doc2.setId(101L);
        doc2.setTitle("Document B");
        doc2.setDeleted(false);

        Document doc3 = new Document();
        doc3.setId(102L);
        doc3.setTitle("Document C");
        doc3.setDeleted(false);

        // Return in different order to verify re-sorting
        when(documentMapper.selectList(any())).thenReturn(Arrays.asList(doc2, doc1, doc3));

        List<Document> result = documentAccessLogService.getRecentAccessedDocuments(1L, 10);

        assertThat(result).hasSize(3);
        // Verify ordering preserved by access recency
        assertThat(result.get(0).getId()).isEqualTo(100L);
        assertThat(result.get(1).getId()).isEqualTo(101L);
        assertThat(result.get(2).getId()).isEqualTo(102L);
    }

    @Test
    @DisplayName("getRecentAccessedDocuments - 无访问历史时返回空列表")
    void getRecentAccessedDocuments_noHistory_returnsEmpty() {
        when(documentAccessLogMapper.findRecentAccessedDocumentIds(1L, 10))
                .thenReturn(Collections.emptyList());

        List<Document> result = documentAccessLogService.getRecentAccessedDocuments(1L, 10);

        assertThat(result).isEmpty();
        verify(documentMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("getRecentAccessedDocuments - userId为null时返回空列表")
    void getRecentAccessedDocuments_nullUserId_returnsEmpty() {
        List<Document> result = documentAccessLogService.getRecentAccessedDocuments(null, 10);

        assertThat(result).isEmpty();
        verify(documentAccessLogMapper, never()).findRecentAccessedDocumentIds(any(), anyInt());
    }

    @Test
    @DisplayName("getRecentAccessedDocuments - mapper返回null时返回空列表")
    void getRecentAccessedDocuments_mapperReturnsNull_returnsEmpty() {
        when(documentAccessLogMapper.findRecentAccessedDocumentIds(1L, 10))
                .thenReturn(null);

        List<Document> result = documentAccessLogService.getRecentAccessedDocuments(1L, 10);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("recordAccess - 支持不同的访问类型")
    void recordAccess_differentAccessTypes_recordsCorrectly() {
        when(documentAccessLogMapper.insert(any(DocumentAccessLog.class))).thenReturn(1);

        documentAccessLogService.recordAccess(1L, 100L, "EDIT");
        documentAccessLogService.recordAccess(1L, 100L, "DOWNLOAD");

        verify(documentAccessLogMapper, times(2)).insert(any(DocumentAccessLog.class));
    }
}
