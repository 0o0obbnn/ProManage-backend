package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IDocumentService;
import com.promanage.service.IDocumentPreviewService;
import com.promanage.service.IDocumentVersionService;
import com.promanage.service.IDocumentFolderService;
import com.promanage.service.IUserService;
import com.promanage.service.ITagService;
import com.promanage.service.IPermissionService;
import com.promanage.service.IDocumentCommentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.mockito.Mockito.mockStatic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * 文档版本上传接口单元测试
 */
@ExtendWith(MockitoExtension.class)
@Transactional
public class DocumentVersionUploadTest {

    private MockMvc mockMvc;

    @Mock
    private IDocumentService documentService;
    @Mock
    private IDocumentPreviewService documentPreviewService;
    @Mock
    private IDocumentVersionService documentVersionService;
    @Mock
    private IDocumentFolderService documentFolderService;
    @Mock
    private IUserService userService;
    @Mock
    private ITagService tagService;
    @Mock
    private IPermissionService permissionService;
    @Mock
    private IDocumentCommentService documentCommentService;

    @InjectMocks
    private DocumentActionController documentActionController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(documentActionController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    public void uploadVersion_shouldSucceed() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "test.txt", "text/plain", "hello".getBytes());
        com.promanage.service.entity.DocumentVersion version = new com.promanage.service.entity.DocumentVersion();
        version.setId(10L);
        version.setDocumentId(1L);
        version.setVersionNumber("1.1");
        version.setCreatorId(1L);
        version.setChangeLog("Test version changes");
        version.setFileUrl("/api/v1/documents/files/123-test.txt");
        version.setFileSize(5L);

        org.mockito.Mockito.when(documentService.uploadVersion(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.any(MultipartFile.class),
                org.mockito.ArgumentMatchers.eq("Test version changes"),
                org.mockito.ArgumentMatchers.eq(1L)
        )).thenReturn(version);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            mockMvc.perform(multipart("/api/v1/documents/1/versions")
                            .file(file)
                            .param("changes", "Test version changes"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.version").value("1.1"));
        }
    }
}
