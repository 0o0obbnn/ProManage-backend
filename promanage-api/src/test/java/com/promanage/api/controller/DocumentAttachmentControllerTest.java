package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentAnchor;
import com.promanage.service.entity.DocumentAttachment;
import com.promanage.service.service.IDocumentAnchorService;
import com.promanage.service.service.IDocumentAttachmentService;
import com.promanage.service.service.IDocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DocumentAttachmentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private IDocumentService documentService;
    @Mock
    private IDocumentAttachmentService documentAttachmentService;
    @Mock
    private IDocumentAnchorService documentAnchorService;

    @InjectMocks
    private DocumentAttachmentController attachmentController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(attachmentController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /documents/{id}/anchors returns anchor list")
    void listAnchors_shouldReturnAnchorList() throws Exception {
        Document doc = new Document();
        doc.setId(1L);
        when(documentService.getById(1L, 99L, false)).thenReturn(doc);

        DocumentAnchor a1 = new DocumentAnchor();
        a1.setDocumentId(1L);
        a1.setAnchorKey("introduction");
        a1.setAnchorType("HEADING");
        a1.setSourceText("Introduction");
        a1.setLineNumber(1);

        when(documentAnchorService.listAnchors(1L)).thenReturn(List.of(a1));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(get("/api/v1/documents/1/anchors"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].anchorKey").value("introduction"))
                    .andExpect(jsonPath("$.data[0].anchorType").value("HEADING"))
                    .andExpect(jsonPath("$.data[0].sourceText").value("Introduction"))
                    .andExpect(jsonPath("$.data[0].lineNumber").value(1));
        }
    }

    @Test
    @DisplayName("GET /documents/{id}/anchors/{key} returns single anchor")
    void getAnchor_shouldReturnSingleAnchor() throws Exception {
        Document doc = new Document();
        doc.setId(1L);
        when(documentService.getById(1L, 99L, false)).thenReturn(doc);

        DocumentAnchor anchor = new DocumentAnchor();
        anchor.setDocumentId(1L);
        anchor.setAnchorKey("getting-started");
        anchor.setAnchorType("HEADING");
        anchor.setSourceText("Getting Started");
        anchor.setLineNumber(5);

        when(documentAnchorService.getAnchor(1L, "getting-started")).thenReturn(anchor);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(get("/api/v1/documents/1/anchors/getting-started"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.anchorKey").value("getting-started"))
                    .andExpect(jsonPath("$.data.anchorType").value("HEADING"))
                    .andExpect(jsonPath("$.data.sourceText").value("Getting Started"))
                    .andExpect(jsonPath("$.data.lineNumber").value(5));
        }
    }

    @Test
    @DisplayName("GET /documents/{id}/anchors/{key} returns 404 when not found")
    void getAnchor_notFound_returnsError() throws Exception {
        Document doc = new Document();
        doc.setId(1L);
        when(documentService.getById(1L, 99L, false)).thenReturn(doc);
        when(documentAnchorService.getAnchor(1L, "missing")).thenReturn(null);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(get("/api/v1/documents/1/anchors/missing"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(404));
        }
    }

    @Test
    @DisplayName("GET /documents/{id}/attachments returns attachment list")
    void shouldListAttachments_whenDocumentExists() throws Exception {
        Document document = new Document();
        document.setId(200L);
        when(documentService.getById(200L, 99L, false)).thenReturn(document);

        DocumentAttachment attachment = new DocumentAttachment();
        attachment.setId(1L);
        attachment.setDocumentId(200L);
        attachment.setFileName("report.pdf");
        attachment.setFilePath("/uploads/report.pdf");
        attachment.setFileSize(204800L);
        attachment.setMimeType("application/pdf");
        attachment.setUploaderId(99L);
        when(documentAttachmentService.listAttachments(200L))
                .thenReturn(List.of(attachment));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(get("/api/v1/documents/200/attachments"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].filename").value("report.pdf"))
                    .andExpect(jsonPath("$.data[0].file_size").value(204800))
                    .andExpect(jsonPath("$.data[0].content_type").value("application/pdf"));
        }
    }

    @Test
    @DisplayName("POST /documents/{id}/attachments uploads file")
    void shouldUploadAttachment_whenValidFile() throws Exception {
        Document document = new Document();
        document.setId(300L);
        when(documentService.getById(300L, 99L, false)).thenReturn(document);

        DocumentAttachment savedAttachment = new DocumentAttachment();
        savedAttachment.setId(1L);
        savedAttachment.setDocumentId(300L);
        savedAttachment.setFileName("notes.txt");
        savedAttachment.setFilePath("/uploads/300/notes.txt");
        savedAttachment.setFileSize(5L);
        savedAttachment.setMimeType("text/plain");
        savedAttachment.setUploaderId(99L);
        when(documentAttachmentService.uploadAttachment(eq(300L), ArgumentMatchers.any(), eq(99L)))
                .thenReturn(savedAttachment);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

            mockMvc.perform(multipart("/api/v1/documents/300/attachments")
                            .file(file))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.filename").value("notes.txt"))
                    .andExpect(jsonPath("$.data.content_type").value("text/plain"));
        }
    }
}
