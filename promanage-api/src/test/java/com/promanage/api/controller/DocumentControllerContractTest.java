package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.response.DocumentDownloadInfo;
import com.promanage.common.entity.User;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentAttachment;
import com.promanage.service.entity.DocumentRelation;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.service.IDocumentAttachmentService;
import com.promanage.service.service.IDocumentFolderService;
import com.promanage.service.service.IDocumentRelationService;
import com.promanage.service.service.IDocumentService;
import com.promanage.service.service.IDocumentVersionService;
import com.promanage.service.service.IPermissionService;
import com.promanage.service.service.ITagService;
import com.promanage.service.service.IUserService;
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

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
    private CommentMapper commentMapper;
    @Mock
    private ITagService tagService;
    @Mock
    private IPermissionService permissionService;
    @Mock
    private IDocumentRelationService documentRelationService;
    @Mock
    private IDocumentAttachmentService documentAttachmentService;

    @InjectMocks
    private DocumentController documentController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(documentController)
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

    @Test
    void shouldReturnRelations_whenRequestingDocumentRelations() throws Exception {
        Document source = new Document();
        source.setId(100L);
        source.setProjectId(10L);
        source.setTitle("源文档");

        Document target = new Document();
        target.setId(101L);
        target.setProjectId(10L);
        target.setTitle("关联文档");

        when(documentService.getById(100L, 99L, false)).thenReturn(source);
        when(documentRelationService.findRelatedByTags(100L, 5)).thenReturn(List.of(target));

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(get("/api/v1/documents/100/relations").param("limit", "5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].target_document.id").value(101));
        }
    }

    @Test
    void shouldCreateRelation_whenValidRequest() throws Exception {
        Document source = new Document();
        source.setId(100L);
        source.setProjectId(10L);
        source.setTitle("源文档");

        Document target = new Document();
        target.setId(101L);
        target.setProjectId(10L);
        target.setTitle("目标文档");

        when(documentService.getById(100L, 99L, false)).thenReturn(source);
        when(documentService.getById(101L, 99L, false)).thenReturn(target);

        DocumentRelation relation = new DocumentRelation();
        relation.setId(1L);
        relation.setSourceDocumentId(100L);
        relation.setTargetDocumentId(101L);
        relation.setRelationType("REFERENCES");
        relation.setDescription("参考文档");
        relation.setCreatorId(99L);
        relation.setCreateTime(java.time.LocalDateTime.now());
        when(documentRelationService.createRelation(100L, 101L, "REFERENCES", "参考文档", 99L))
                .thenReturn(relation);

        User creator = new User();
        creator.setId(99L);
        creator.setUsername("testuser");
        creator.setRealName("测试用户");
        creator.setAvatar(null);
        when(userService.getById(99L)).thenReturn(creator);

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(post("/api/v1/documents/100/relations")
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "targetDocumentId": 101,
                                      "relationType": "REFERENCES",
                                      "description": "参考文档"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.target_document.id").value(101))
                    .andExpect(jsonPath("$.data.relation_type").value("REFERENCES"));
        }
    }

    @Test
    void shouldListAttachments_whenDocumentExists() throws Exception {
        Document document = new Document();
        document.setId(200L);
        document.setProjectId(10L);
        document.setTitle("带附件的文档");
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

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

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
    void shouldUploadAttachment_whenValidFile() throws Exception {
        Document document = new Document();
        document.setId(300L);
        document.setProjectId(10L);
        document.setTitle("上传附件的文档");
        when(documentService.getById(300L, 99L, false)).thenReturn(document);

        DocumentAttachment savedAttachment = new DocumentAttachment();
        savedAttachment.setId(1L);
        savedAttachment.setDocumentId(300L);
        savedAttachment.setFileName("notes.txt");
        savedAttachment.setFilePath("/uploads/300/notes.txt");
        savedAttachment.setFileSize(5L);
        savedAttachment.setMimeType("text/plain");
        savedAttachment.setUploaderId(99L);
        when(documentAttachmentService.uploadAttachment(eq(300L), any(), eq(99L)))
                .thenReturn(savedAttachment);

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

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
