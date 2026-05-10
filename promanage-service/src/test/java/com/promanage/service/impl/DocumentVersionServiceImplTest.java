package com.promanage.service.impl;

import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentVersionMapper;
import com.promanage.service.service.IPermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentVersionServiceImpl 单元测试")
class DocumentVersionServiceImplTest {

    @Mock
    private DocumentVersionMapper documentVersionMapper;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private IPermissionService permissionService;

    @InjectMocks
    private DocumentVersionServiceImpl documentVersionService;

    private Document testDocument;
    private DocumentVersion testVersion;
    private static final Long DOCUMENT_ID = 1L;
    private static final Long PROJECT_ID = 10L;
    private static final Long USER_ID = 100L;

    @BeforeEach
    void setUp() {
        testDocument = new Document();
        testDocument.setId(DOCUMENT_ID);
        testDocument.setProjectId(PROJECT_ID);
        testDocument.setCreatorId(USER_ID);

        testVersion = new DocumentVersion();
        testVersion.setId(1L);
        testVersion.setDocumentId(DOCUMENT_ID);
        testVersion.setVersionNumber(String.valueOf(1));
        testVersion.setContent("测试文档内容");
        testVersion.setCreatorId(USER_ID);
        testVersion.setChangeLog("初始版本");
    }

    @Test
    @DisplayName("should list versions for document")
    void shouldListVersions_whenDocumentIdProvided() {
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(permissionService.isProjectMember(PROJECT_ID, USER_ID)).thenReturn(true);
        when(documentVersionMapper.findByDocumentId(DOCUMENT_ID))
            .thenReturn(Arrays.asList(testVersion));

        List<DocumentVersion> result = documentVersionService.listVersions(DOCUMENT_ID, USER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDocumentId()).isEqualTo(DOCUMENT_ID);
        verify(documentVersionMapper).findByDocumentId(DOCUMENT_ID);
    }

    @Test
    @DisplayName("should return empty list when no versions exist")
    void shouldReturnEmptyList_whenNoVersionsExist() {
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(permissionService.isProjectMember(PROJECT_ID, USER_ID)).thenReturn(true);
        when(documentVersionMapper.findByDocumentId(DOCUMENT_ID))
            .thenReturn(Collections.emptyList());

        List<DocumentVersion> result = documentVersionService.listVersions(DOCUMENT_ID, USER_ID);

        assertThat(result).isEmpty();
    }
}
