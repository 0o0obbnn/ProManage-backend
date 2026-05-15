package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.result.PageResult;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentAnchor;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.service.IDocumentAnchorService;
import com.promanage.service.service.IDocumentAttachmentService;
import com.promanage.service.service.IDocumentFolderService;
import com.promanage.service.service.IDocumentPreviewService;
import com.promanage.service.service.IDocumentRelationService;
import com.promanage.service.service.IDocumentService;
import com.promanage.service.service.IDocumentVersionService;
import com.promanage.service.service.IPermissionService;
import com.promanage.service.service.ITagService;
import com.promanage.service.service.IUserService;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
    private CommentMapper commentMapper;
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
    private IDocumentAnchorService documentAnchorService;

    @InjectMocks
    private DocumentController documentController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(documentController)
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

    @Test
    void listAnchors_shouldReturnAnchorList() throws Exception {
        Document doc = new Document();
        doc.setId(1L);
        when(documentService.getById(1L, 100L, false)).thenReturn(doc);

        DocumentAnchor a1 = new DocumentAnchor();
        a1.setDocumentId(1L);
        a1.setAnchorKey("introduction");
        a1.setAnchorType("HEADING");
        a1.setSourceText("Introduction");
        a1.setLineNumber(1);

        when(documentAnchorService.listAnchors(1L)).thenReturn(List.of(a1));

        mockMvc.perform(get("/api/v1/documents/1/anchors")
                        .with(authenticatedUser(100L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].anchorKey").value("introduction"))
                .andExpect(jsonPath("$.data[0].anchorType").value("HEADING"))
                .andExpect(jsonPath("$.data[0].sourceText").value("Introduction"))
                .andExpect(jsonPath("$.data[0].lineNumber").value(1));
    }

    @Test
    void getAnchor_shouldReturnSingleAnchor() throws Exception {
        Document doc = new Document();
        doc.setId(1L);
        when(documentService.getById(1L, 100L, false)).thenReturn(doc);

        DocumentAnchor anchor = new DocumentAnchor();
        anchor.setDocumentId(1L);
        anchor.setAnchorKey("getting-started");
        anchor.setAnchorType("HEADING");
        anchor.setSourceText("Getting Started");
        anchor.setLineNumber(5);

        when(documentAnchorService.getAnchor(1L, "getting-started")).thenReturn(anchor);

        mockMvc.perform(get("/api/v1/documents/1/anchors/getting-started")
                        .with(authenticatedUser(100L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.anchorKey").value("getting-started"))
                .andExpect(jsonPath("$.data.anchorType").value("HEADING"))
                .andExpect(jsonPath("$.data.sourceText").value("Getting Started"))
                .andExpect(jsonPath("$.data.lineNumber").value(5));
    }

    @Test
    void getAnchor_notFound_returnsError() throws Exception {
        Document doc = new Document();
        doc.setId(1L);
        when(documentService.getById(1L, 100L, false)).thenReturn(doc);
        when(documentAnchorService.getAnchor(1L, "missing")).thenReturn(null);

        mockMvc.perform(get("/api/v1/documents/1/anchors/missing")
                        .with(authenticatedUser(100L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }
}
