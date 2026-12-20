package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.response.DocumentDownloadInfo;
import com.promanage.service.entity.Document;
import com.promanage.service.IDocumentCommentService;
import com.promanage.service.IDocumentFolderService;
import com.promanage.service.IDocumentService;
import com.promanage.service.IDocumentVersionService;
import com.promanage.service.IPermissionService;
import com.promanage.service.ITagService;
import com.promanage.service.IUserService;
import com.promanage.service.IAnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DocumentControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private IDocumentService documentService;
    @Mock
    private IDocumentVersionService documentVersionService;
    @Mock
    private IDocumentFolderService documentFolderService;
    @Mock
    private IUserService userService;
    @Mock
    private IDocumentCommentService documentCommentService;
    @Mock
    private ITagService tagService;
    @Mock
    private IPermissionService permissionService;
    @Mock
    private IAnalyticsService analyticsService;

    @InjectMocks
    private DocumentActionController documentActionController;

    @InjectMocks
    private DocumentQueryController documentQueryController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(documentActionController, documentQueryController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldUploadDocument_whenValidMultipartRequest() throws Exception {
        Document uploaded = new Document();
        uploaded.setId(100L);
        uploaded.setProjectId(10L);
        uploaded.setTitle("设计文档");
        uploaded.setFileUrl("https://example.com/doc.pdf");

        when(documentService.upload(any(), eq(99L))).thenReturn(uploaded);

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            MockMultipartFile file = new MockMultipartFile("file", "doc.pdf", "application/pdf", "pdf".getBytes());
            mockMvc.perform(multipart("/api/v1/projects/10/documents/upload")
                            .file(file)
                            .param("title", "设计文档")
                            .param("description", "desc"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.id").value(100))
                    .andExpect(jsonPath("$.data.title").value("设计文档"));
        }
    }

    @Test
    void shouldReturnDownloadInfo_whenDocumentExists() throws Exception {
        DocumentDownloadInfo info = new DocumentDownloadInfo();
        info.setFileUrl("https://example.com/doc.pdf");
        info.setFileName("设计文档");
        info.setFileSize(1024L);
        info.setContentType("application/pdf");
        when(documentService.getDownloadInfo(100L, 99L)).thenReturn(info);

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(get("/api/v1/documents/100/download-info"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.file_url").value("https://example.com/doc.pdf"));
        }
    }

}
