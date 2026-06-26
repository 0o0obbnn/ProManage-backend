package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.IDocumentCommentService;
import com.promanage.service.IDocumentAttachmentService;
import com.promanage.service.IDocumentFolderService;
import com.promanage.service.IDocumentPreviewService;
import com.promanage.service.IDocumentRelationService;
import com.promanage.service.IDocumentService;
import com.promanage.service.IDocumentVersionService;
import com.promanage.service.IPermissionService;
import com.promanage.service.ITagService;
import com.promanage.service.IUserService;
import com.promanage.service.IAnalyticsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DocumentControllerTest {

    @Mock
    private IDocumentService documentService;
    @Mock
    private IDocumentPreviewService documentPreviewService;
    @Mock
    private IDocumentFolderService documentFolderService;
    @Mock
    private IUserService userService;
    @Mock
    private IDocumentCommentService documentCommentService;
    @Mock
    private IDocumentAttachmentService documentAttachmentService;
    @Mock
    private ITagService tagService;
    @Mock
    private IDocumentRelationService documentRelationService;
    @Mock
    private IDocumentVersionService documentVersionService;
    @Mock
    private IPermissionService permissionService;
    @Mock
    private IAnalyticsService analyticsService;

    @InjectMocks
    private DocumentActionController documentActionController;

    @InjectMocks
    private DocumentQueryController documentQueryController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(documentActionController, documentQueryController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void searchDocuments_shouldReturnDocuments() throws Exception {
        PageResult<Document> pageResult = PageResult.of(Collections.emptyList(), 0L, 1, 20);
        when(documentService.searchDocuments(any(DocumentSearchRequest.class), anyLong())).thenReturn(pageResult);
        when(permissionService.isProjectMember(100L, 1L)).thenReturn(true);

        mockMvc.perform(get("/api/v1/documents/search")
                        .param("page", "1")
                        .param("size", "20")
                        .param("projectId", "1")
                        .param("status", "2")
                        .param("keyword", "test")
                        .param("folderId", "3")
                        .param("creatorId", "4")
                        .param("type", "PRD")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(authenticatedUser(100L, "document:search")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("操作成功"));
    }

    @Test
    void searchDocuments_withTimeRange_shouldReturnDocuments() throws Exception {
        PageResult<Document> pageResult = PageResult.of(Collections.emptyList(), 0L, 1, 20);
        when(documentService.searchDocuments(any(DocumentSearchRequest.class), anyLong())).thenReturn(pageResult);

        mockMvc.perform(get("/api/v1/documents/search")
                        .param("page", "1")
                        .param("size", "20")
                        .param("startTime", "2023-01-01T00:00:00")
                        .param("endTime", "2023-12-31T23:59:59")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(authenticatedUser(100L, "document:search")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("操作成功"));
    }

    @Test
    void getDocument_whenForbidden_shouldReturn403() throws Exception {
        when(documentService.getById(eq(99L), eq(100L), eq(true)))
                .thenThrow(new BusinessException(ResultCode.FORBIDDEN, "无权查看此文档"));

        mockMvc.perform(get("/api/v1/documents/99")
                        .with(authenticatedUser(100L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.message").value("无权查看此文档"));
    }

    @Test
    void getDocument_whenNotFound_shouldReturn404() throws Exception {
        when(documentService.getById(eq(88L), eq(100L), eq(true)))
                .thenThrow(new BusinessException(ResultCode.NOT_FOUND, "文档不存在"));

        mockMvc.perform(get("/api/v1/documents/88")
                        .with(authenticatedUser(100L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("文档不存在"));
    }

    private RequestPostProcessor authenticatedUser(Long userId, String... authorities) {
        return request -> {
            List<GrantedAuthority> grantedAuthorities = new java.util.ArrayList<>();
            for (String authority : authorities) {
                grantedAuthorities.add(new SimpleGrantedAuthority(authority));
            }
            UsernamePasswordAuthenticationToken authenticationToken =
                    new UsernamePasswordAuthenticationToken("mockUser", "password", grantedAuthorities);
            authenticationToken.setDetails(Collections.singletonMap("userId", userId));
            SecurityContextHolder.getContext().setAuthentication(authenticationToken);
            request.setUserPrincipal(authenticationToken);
            return request;
        };
    }

    @Test
    void previewDocument_markdown_returnsRenderedHtml() throws Exception {
        Document doc = new Document();
        doc.setId(1L);
        doc.setContentType("markdown");
        doc.setContent("## Hello\n\n**bold**");

        when(documentService.getById(1L, 100L, false)).thenReturn(doc);
        IDocumentPreviewService.PreviewResult previewResult =
                IDocumentPreviewService.PreviewResult.supported(1L, "HTML", "<h2>Hello</h2><p><strong>bold</strong></p>");
        when(documentPreviewService.preview(doc)).thenReturn(previewResult);

        mockMvc.perform(get("/api/v1/documents/1/preview")
                        .with(authenticatedUser(100L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.documentId").value(1))
                .andExpect(jsonPath("$.data.previewType").value("HTML"))
                .andExpect(jsonPath("$.data.supported").value(true))
                .andExpect(jsonPath("$.data.content").value("<h2>Hello</h2><p><strong>bold</strong></p>"));
    }

    @Test
    void previewDocument_binary_returnsUnsupported() throws Exception {
        Document doc = new Document();
        doc.setId(2L);
        doc.setContentType("application/pdf");
        doc.setContent(null);

        when(documentService.getById(2L, 100L, false)).thenReturn(doc);
        IDocumentPreviewService.PreviewResult previewResult =
                IDocumentPreviewService.PreviewResult.unsupported(2L, "Preview not supported for binary content type: application/pdf");
        when(documentPreviewService.preview(doc)).thenReturn(previewResult);

        mockMvc.perform(get("/api/v1/documents/2/preview")
                        .with(authenticatedUser(100L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.documentId").value(2))
                .andExpect(jsonPath("$.data.supported").value(false))
                .andExpect(jsonPath("$.data.reason").value("Preview not supported for binary content type: application/pdf"));
    }

}
