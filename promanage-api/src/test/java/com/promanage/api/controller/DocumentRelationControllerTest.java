package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentRelation;
import com.promanage.service.service.IDocumentRelationService;
import com.promanage.service.service.IDocumentService;
import com.promanage.service.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DocumentRelationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private IDocumentService documentService;
    @Mock
    private IDocumentRelationService documentRelationService;
    @Mock
    private IUserService userService;

    @InjectMocks
    private DocumentRelationController relationController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(relationController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /documents/{id}/relations returns relations with tag recommendations")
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
        com.promanage.service.dto.response.RelatedDocumentDTO relatedDto =
                com.promanage.service.dto.response.RelatedDocumentDTO.builder()
                        .document(target)
                        .recommendationReason(com.promanage.service.dto.response.RelatedDocumentDTO.RecommendationReason.builder()
                                .algorithm("tag_overlap")
                                .matchedSignals(List.of("tag:1"))
                                .confidenceScore(0.75)
                                .build())
                        .build();
        when(documentRelationService.findRelatedByTags(100L, 5)).thenReturn(List.of(relatedDto));
        when(documentRelationService.findRelationsByDocumentId(100L)).thenReturn(List.of());

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(get("/api/v1/documents/100/relations").param("limit", "5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].target_document.id").value(101));
        }
    }

    @Test
    @DisplayName("POST /documents/{id}/relations creates relation")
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
        relation.setCreateTime(LocalDateTime.now());
        when(documentRelationService.createRelation(100L, 101L, "REFERENCES", "参考文档", 99L))
                .thenReturn(relation);

        User creator = new User();
        creator.setId(99L);
        creator.setUsername("testuser");
        creator.setRealName("测试用户");
        creator.setAvatar(null);
        when(userService.getById(99L)).thenReturn(creator);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(post("/api/v1/documents/100/relations")
                            .contentType(MediaType.APPLICATION_JSON)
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
    @DisplayName("DELETE /documents/{id}/relations/{rid} deletes relation")
    void shouldDeleteRelation_whenExists() throws Exception {
        Document doc = new Document();
        doc.setId(100L);
        when(documentService.getById(100L, 99L, false)).thenReturn(doc);

        DocumentRelation relation = new DocumentRelation();
        relation.setId(1L);
        relation.setSourceDocumentId(100L);
        relation.setTargetDocumentId(101L);
        relation.setRelationType("REFERENCES");
        when(documentRelationService.findRelationsByDocumentId(100L)).thenReturn(List.of(relation));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            mockMvc.perform(delete("/api/v1/documents/100/relations/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        }
    }
}
