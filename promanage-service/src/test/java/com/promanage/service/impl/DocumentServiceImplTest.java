package com.promanage.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.result.PageResult;
import com.promanage.service.IProjectService;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.service.IDocumentFolderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentServiceImplTest {

    @Mock
    private DocumentMapper documentMapper;
    
    @Mock
    private IDocumentFolderService documentFolderService;
    
    @Mock
    private IProjectService projectService;
    
    @Mock
    private DocumentSearchService documentSearchService;
    
    @Mock
    private DocumentPermissionService documentPermissionService;
    
    @Mock
    private DocumentTagManagementService documentTagManagementService;
    
    @Mock
    private DocumentStatisticsService documentStatisticsService;

    @InjectMocks
    private DocumentServiceImpl documentService;

    @BeforeEach
    void setUp() {
    }

    @Test
    void searchDocuments_withAllParameters_shouldReturnFilteredResults() {
        // Given
        DocumentSearchRequest request = new DocumentSearchRequest();
        request.setPage(1);
        request.setPageSize(20);
        request.setProjectId(1L);

        PageResult<Document> expectedResult = PageResult.of(Collections.emptyList(), 0L, 1, 20);

        when(documentSearchService.searchDocuments(any())).thenReturn(expectedResult);

        // When
        PageResult<Document> result = documentService.searchDocuments(request, 1L);

        // Then
        assertNotNull(result);
        assertEquals(0, result.getTotal());
        verify(documentSearchService, times(1)).searchDocuments(any());
    }

    @Test
    void searchDocuments_withMinimalParameters_shouldReturnResults() {
        // Given
        DocumentSearchRequest request = new DocumentSearchRequest();
        request.setPage(1);
        request.setPageSize(20);

        PageResult<Document> expectedResult = PageResult.of(Collections.emptyList(), 0L, 1, 20);

        when(documentSearchService.searchDocuments(any())).thenReturn(expectedResult);

        // When
        PageResult<Document> result = documentService.searchDocuments(request, 1L);

        // Then
        assertNotNull(result);
        assertEquals(0, result.getTotal());
        verify(documentSearchService, times(1)).searchDocuments(any());
    }
}
