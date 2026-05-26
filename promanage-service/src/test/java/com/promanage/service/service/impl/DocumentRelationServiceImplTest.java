package com.promanage.service.service.impl;

import com.promanage.service.dto.response.RelatedDocumentDTO;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentRelation;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentRelationMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentRelationServiceImpl tests")
class DocumentRelationServiceImplTest {

    @Mock
    private DocumentTagMapper documentTagMapper;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private DocumentRelationMapper documentRelationMapper;

    @InjectMocks
    private DocumentRelationServiceImpl documentRelationService;

    private static final Long DOC_ID_1 = 1L;
    private static final Long DOC_ID_2 = 2L;
    private static final Long DOC_ID_3 = 3L;
    private static final Long USER_ID = 100L;

    @Nested
    @DisplayName("createRelation")
    class CreateRelationTests {

        @Test
        @DisplayName("persists relation and returns entity with generated id")
        void createRelation_validInput_persistsAndReturns() {
            // The mapper insert call sets the id on the entity via MyBatis-Plus
            when(documentRelationMapper.existsRelation(DOC_ID_1, DOC_ID_2, "REFERENCES")).thenReturn(false);
            when(documentRelationMapper.insert(any(DocumentRelation.class))).thenAnswer(invocation -> {
                DocumentRelation rel = invocation.getArgument(0);
                rel.setId(501L);
                return 1;
            });

            DocumentRelation result = documentRelationService.createRelation(
                    DOC_ID_1, DOC_ID_2, "REFERENCES", "test relation", USER_ID);

            assertThat(result.getId()).isEqualTo(501L);
            assertThat(result.getSourceDocumentId()).isEqualTo(DOC_ID_1);
            assertThat(result.getTargetDocumentId()).isEqualTo(DOC_ID_2);
            assertThat(result.getRelationType()).isEqualTo("REFERENCES");
            assertThat(result.getDescription()).isEqualTo("test relation");
            assertThat(result.getCreatorId()).isEqualTo(USER_ID);
            assertThat(result.getDeleted()).isFalse();

            verify(documentRelationMapper).insert(any(DocumentRelation.class));
        }

        @Test
        @DisplayName("normalizes relation type to uppercase")
        void createRelation_lowercaseType_normalizesToUppercase() {
            when(documentRelationMapper.existsRelation(DOC_ID_1, DOC_ID_2, "DEPENDS_ON")).thenReturn(false);
            when(documentRelationMapper.insert(any(DocumentRelation.class))).thenReturn(1);

            DocumentRelation result = documentRelationService.createRelation(
                    DOC_ID_1, DOC_ID_2, " depends_on ", "test", USER_ID);

            assertThat(result.getRelationType()).isEqualTo("DEPENDS_ON");
        }

        @Test
        @DisplayName("rejects self-referential relation")
        void createRelation_sameDocument_throws() {
            assertThatThrownBy(() -> documentRelationService.createRelation(
                    DOC_ID_1, DOC_ID_1, "REFERENCES", "self", USER_ID))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("不能创建文档与自身的关联关系");

            verify(documentRelationMapper, never()).insert(any(DocumentRelation.class));
        }

        @Test
        @DisplayName("rejects invalid relation type")
        void createRelation_invalidType_throws() {
            assertThatThrownBy(() -> documentRelationService.createRelation(
                    DOC_ID_1, DOC_ID_2, "INVALID", "test", USER_ID))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("无效的关联类型");

            verify(documentRelationMapper, never()).insert(any(DocumentRelation.class));
        }

        @Test
        @DisplayName("rejects duplicate relation")
        void createRelation_duplicate_throws() {
            when(documentRelationMapper.existsRelation(DOC_ID_1, DOC_ID_2, "REFERENCES")).thenReturn(true);

            assertThatThrownBy(() -> documentRelationService.createRelation(
                    DOC_ID_1, DOC_ID_2, "REFERENCES", "dup", USER_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("已存在");

            verify(documentRelationMapper, never()).insert(any(DocumentRelation.class));
        }

        @Test
        @DisplayName("rejects null sourceDocumentId")
        void createRelation_nullSource_throws() {
            assertThatThrownBy(() -> documentRelationService.createRelation(
                    null, DOC_ID_2, "REFERENCES", "test", USER_ID))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("rejects null creatorId")
        void createRelation_nullCreator_throws() {
            assertThatThrownBy(() -> documentRelationService.createRelation(
                    DOC_ID_1, DOC_ID_2, "REFERENCES", "test", null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("findRelationsByDocumentId")
    class FindRelationsTests {

        @Test
        @DisplayName("delegates to mapper")
        void findRelations_delegatesToMapper() {
            List<DocumentRelation> expected = List.of(
                    createRelation(1L, DOC_ID_1, DOC_ID_2, "REFERENCES"),
                    createRelation(2L, DOC_ID_2, DOC_ID_1, "DEPENDS_ON"));
            when(documentRelationMapper.findByDocumentId(DOC_ID_1)).thenReturn(expected);

            List<DocumentRelation> result = documentRelationService.findRelationsByDocumentId(DOC_ID_1);

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getRelationType()).isEqualTo("REFERENCES");
            assertThat(result.get(1).getRelationType()).isEqualTo("DEPENDS_ON");
        }

        @Test
        @DisplayName("returns empty list when no relations")
        void findRelations_noRelations_returnsEmpty() {
            when(documentRelationMapper.findByDocumentId(DOC_ID_1)).thenReturn(List.of());

            List<DocumentRelation> result = documentRelationService.findRelationsByDocumentId(DOC_ID_1);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("rejects null documentId")
        void findRelations_nullId_throws() {
            assertThatThrownBy(() -> documentRelationService.findRelationsByDocumentId(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("deleteRelation")
    class DeleteRelationTests {

        @Test
        @DisplayName("soft-deletes existing relation")
        void deleteRelation_existing_returnsTrue() {
            when(documentRelationMapper.softDeleteRelation(DOC_ID_1, DOC_ID_2, "REFERENCES", USER_ID))
                    .thenReturn(1);

            boolean result = documentRelationService.deleteRelation(DOC_ID_1, DOC_ID_2, "REFERENCES", USER_ID);

            assertThat(result).isTrue();
            verify(documentRelationMapper).softDeleteRelation(DOC_ID_1, DOC_ID_2, "REFERENCES", USER_ID);
        }

        @Test
        @DisplayName("returns false for non-existent relation")
        void deleteRelation_nonExistent_returnsFalse() {
            when(documentRelationMapper.softDeleteRelation(DOC_ID_1, DOC_ID_2, "REFERENCES", USER_ID))
                    .thenReturn(0);

            boolean result = documentRelationService.deleteRelation(DOC_ID_1, DOC_ID_2, "REFERENCES", USER_ID);

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("normalizes relation type on delete")
        void deleteRelation_normalizesType() {
            when(documentRelationMapper.softDeleteRelation(DOC_ID_1, DOC_ID_2, "REFERENCES", USER_ID))
                    .thenReturn(1);

            documentRelationService.deleteRelation(DOC_ID_1, DOC_ID_2, " references ", USER_ID);

            verify(documentRelationMapper).softDeleteRelation(DOC_ID_1, DOC_ID_2, "REFERENCES", USER_ID);
        }
    }

    @Nested
    @DisplayName("findRelatedByTags")
    class FindRelatedByTagsTests {

        @Test
        @DisplayName("returns empty when document has no tags")
        void findRelatedByTags_noTags_returnsEmpty() {
            when(documentTagMapper.findTagIdsByDocumentId(DOC_ID_1)).thenReturn(List.of());

            List<RelatedDocumentDTO> result =
                    documentRelationService.findRelatedByTags(DOC_ID_1, 10);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("returns empty on exception")
        void findRelatedByTags_exception_returnsEmpty() {
            when(documentTagMapper.findTagIdsByDocumentId(DOC_ID_1))
                    .thenThrow(new RuntimeException("db error"));

            List<RelatedDocumentDTO> result =
                    documentRelationService.findRelatedByTags(DOC_ID_1, 10);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("returns related documents with recommendation reasons")
        void findRelatedByTags_withOverlap_returnsDocumentsWithReasons() {
            // Document 1 has tags 10, 20
            when(documentTagMapper.findTagIdsByDocumentId(DOC_ID_1)).thenReturn(List.of(10L, 20L));
            // Tag 10 is shared with DOC_ID_2 and DOC_ID_3
            when(documentTagMapper.findDocumentIdsByTagId(10L)).thenReturn(List.of(DOC_ID_1, DOC_ID_2, DOC_ID_3));
            // Tag 20 is shared with DOC_ID_2 only
            when(documentTagMapper.findDocumentIdsByTagId(20L)).thenReturn(List.of(DOC_ID_1, DOC_ID_2));

            Document doc2 = createDocument(DOC_ID_2, "Doc 2");
            Document doc3 = createDocument(DOC_ID_3, "Doc 3");

            when(documentMapper.selectList(any())).thenReturn(List.of(doc2, doc3));

            List<RelatedDocumentDTO> result =
                    documentRelationService.findRelatedByTags(DOC_ID_1, 10);

            assertThat(result).hasSize(2);

            // DOC_ID_2 shares 2 out of 2 tags -> confidence 1.0
            RelatedDocumentDTO dto2 = result.stream()
                    .filter(d -> d.getDocument().getId().equals(DOC_ID_2))
                    .findFirst()
                    .orElseThrow();
            assertThat(dto2.getRecommendationReason()).isNotNull();
            assertThat(dto2.getRecommendationReason().getAlgorithm()).isEqualTo("tag_overlap");
            assertThat(dto2.getRecommendationReason().getConfidenceScore()).isEqualTo(1.0);
            assertThat(dto2.getRecommendationReason().getMatchedSignals()).contains("tag:10", "tag:20");

            // DOC_ID_3 shares 1 out of 2 tags -> confidence 0.5
            RelatedDocumentDTO dto3 = result.stream()
                    .filter(d -> d.getDocument().getId().equals(DOC_ID_3))
                    .findFirst()
                    .orElseThrow();
            assertThat(dto3.getRecommendationReason()).isNotNull();
            assertThat(dto3.getRecommendationReason().getAlgorithm()).isEqualTo("tag_overlap");
            assertThat(dto3.getRecommendationReason().getConfidenceScore()).isEqualTo(0.5);
            assertThat(dto3.getRecommendationReason().getMatchedSignals()).containsExactly("tag:10");
        }

        @Test
        @DisplayName("excludes source document from results")
        void findRelatedByTags_excludesSourceDocument() {
            when(documentTagMapper.findTagIdsByDocumentId(DOC_ID_1)).thenReturn(List.of(10L));
            // Tag 10 is only on DOC_ID_1 (self)
            when(documentTagMapper.findDocumentIdsByTagId(10L)).thenReturn(List.of(DOC_ID_1));

            List<RelatedDocumentDTO> result =
                    documentRelationService.findRelatedByTags(DOC_ID_1, 10);

            assertThat(result).isEmpty();
        }
    }

    private Document createDocument(Long id, String title) {
        Document doc = new Document();
        doc.setId(id);
        doc.setTitle(title);
        doc.setDeleted(false);
        return doc;
    }

    private DocumentRelation createRelation(Long id, Long sourceId, Long targetId, String type) {
        DocumentRelation rel = new DocumentRelation();
        rel.setId(id);
        rel.setSourceDocumentId(sourceId);
        rel.setTargetDocumentId(targetId);
        rel.setRelationType(type);
        rel.setDeleted(false);
        return rel;
    }
}
