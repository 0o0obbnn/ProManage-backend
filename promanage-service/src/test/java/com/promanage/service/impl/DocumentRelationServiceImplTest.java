package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.response.RelatedDocumentDTO;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentRelation;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentRelationMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentRelationServiceImpl 单元测试")
class DocumentRelationServiceImplTest {

    private static final Long DOC_ID = 1L;
    private static final Long TARGET_DOC_ID = 2L;
    private static final Long CREATOR_ID = 9L;

    @Mock
    private DocumentTagMapper documentTagMapper;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private DocumentRelationMapper documentRelationMapper;

    @InjectMocks
    private DocumentRelationServiceImpl service;

    @BeforeAll
    static void initEntityMeta() {
        // LambdaQueryWrapper 解析 Document::getXxx 列名需要实体的 TableInfo 缓存
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Document.class);
    }

    private Document document(final Long id) {
        final Document d = new Document();
        d.setId(id);
        return d;
    }

    @Test
    @DisplayName("createRelation：正常路径落库字段完整（targetType 固定 DOCUMENT，deleted=false）")
    void shouldCreateRelation() {
        when(documentRelationMapper.existsRelation(DOC_ID, TARGET_DOC_ID, "REFERENCES")).thenReturn(false);

        final DocumentRelation result = service.createRelation(DOC_ID, TARGET_DOC_ID, "REFERENCES", "说明", CREATOR_ID);

        final ArgumentCaptor<DocumentRelation> captor = ArgumentCaptor.forClass(DocumentRelation.class);
        verify(documentRelationMapper).insert(captor.capture());
        final DocumentRelation saved = captor.getValue();
        assertThat(saved.getSourceDocId()).isEqualTo(DOC_ID);
        assertThat(saved.getTargetId()).isEqualTo(TARGET_DOC_ID);
        assertThat(saved.getTargetType()).isEqualTo("DOCUMENT");
        assertThat(saved.getRelationType()).isEqualTo("REFERENCES");
        assertThat(saved.getCreatorId()).isEqualTo(CREATOR_ID);
        assertThat(saved.getDeleted()).isFalse();
        assertThat(result).isSameAs(saved);
    }

    @Test
    @DisplayName("createRelation：relationType 大小写与空白归一化为大写")
    void shouldNormalizeRelationType() {
        when(documentRelationMapper.existsRelation(DOC_ID, TARGET_DOC_ID, "DEPENDS_ON")).thenReturn(false);

        service.createRelation(DOC_ID, TARGET_DOC_ID, " depends_on ", null, CREATOR_ID);

        final ArgumentCaptor<DocumentRelation> captor = ArgumentCaptor.forClass(DocumentRelation.class);
        verify(documentRelationMapper).insert(captor.capture());
        assertThat(captor.getValue().getRelationType()).isEqualTo("DEPENDS_ON");
    }

    @Test
    @DisplayName("createRelation：源与目标相同抛 IllegalArgumentException 且不落库")
    void shouldRejectSelfRelation() {
        assertThatThrownBy(() -> service.createRelation(DOC_ID, DOC_ID, "REFERENCES", null, CREATOR_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("不能创建文档与自身的关联关系");

        verifyNoInteractions(documentRelationMapper);
    }

    @Test
    @DisplayName("createRelation：无效关联类型抛 IllegalArgumentException 且不落库")
    void shouldRejectInvalidRelationType() {
        assertThatThrownBy(() -> service.createRelation(DOC_ID, TARGET_DOC_ID, "INVALID_TYPE", null, CREATOR_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("无效的关联类型")
                .hasMessageContaining("INVALID_TYPE");

        verifyNoInteractions(documentRelationMapper);
    }

    @Test
    @DisplayName("createRelation：四个必填参数为 null 逐一抛 NullPointerException")
    void shouldRejectNullArguments() {
        assertThatThrownBy(() -> service.createRelation(null, TARGET_DOC_ID, "REFERENCES", null, CREATOR_ID))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("源文档ID不能为空");
        assertThatThrownBy(() -> service.createRelation(DOC_ID, null, "REFERENCES", null, CREATOR_ID))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("目标文档ID不能为空");
        assertThatThrownBy(() -> service.createRelation(DOC_ID, TARGET_DOC_ID, null, null, CREATOR_ID))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("关联类型不能为空");
        assertThatThrownBy(() -> service.createRelation(DOC_ID, TARGET_DOC_ID, "REFERENCES", null, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("创建人ID不能为空");

        verifyNoInteractions(documentRelationMapper);
    }

    @Test
    @DisplayName("createRelation：重复关联抛 BusinessException(CONFLICT) 且不重复落库")
    void shouldRejectDuplicateRelation() {
        when(documentRelationMapper.existsRelation(DOC_ID, TARGET_DOC_ID, "REFERENCES")).thenReturn(true);

        final Throwable thrown = catchThrowable(
                () -> service.createRelation(DOC_ID, TARGET_DOC_ID, "REFERENCES", null, CREATOR_ID));

        assertThat(thrown).isInstanceOf(BusinessException.class);
        assertThat(((BusinessException) thrown).getCode()).isEqualTo(ResultCode.CONFLICT.getCode());
        assertThat(thrown.getMessage()).contains("已存在");
        verify(documentRelationMapper, never()).insert(any(DocumentRelation.class));
    }

    @Test
    @DisplayName("deleteRelation：影响行数大于 0 返回 true")
    void shouldReturnTrueWhenSoftDeleteHits() {
        when(documentRelationMapper.softDeleteRelation(DOC_ID, TARGET_DOC_ID, "DEPENDS_ON", CREATOR_ID)).thenReturn(1);

        assertThat(service.deleteRelation(DOC_ID, TARGET_DOC_ID, "DEPENDS_ON", CREATOR_ID)).isTrue();
    }

    @Test
    @DisplayName("deleteRelation：无匹配记录返回 false，类型同样归一化")
    void shouldReturnFalseWhenNothingDeleted() {
        when(documentRelationMapper.softDeleteRelation(DOC_ID, TARGET_DOC_ID, "RELATED_TO", CREATOR_ID)).thenReturn(0);

        assertThat(service.deleteRelation(DOC_ID, TARGET_DOC_ID, " related_to ", CREATOR_ID)).isFalse();
    }

    @Test
    @DisplayName("findRelationsByDocumentId：委托 mapper 返回，null 入参抛 NPE")
    void shouldDelegateFindRelations() {
        final DocumentRelation relation = new DocumentRelation();
        when(documentRelationMapper.findByDocumentId(DOC_ID)).thenReturn(List.of(relation));

        assertThat(service.findRelationsByDocumentId(DOC_ID)).containsExactly(relation);
        assertThatThrownBy(() -> service.findRelationsByDocumentId(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("文档ID不能为空");
    }

    @Test
    @DisplayName("findRelatedByTags：无标签直接返回空列表且不查文档")
    void shouldReturnEmptyWhenNoTags() {
        when(documentTagMapper.findTagIdsByDocumentId(DOC_ID)).thenReturn(List.of());

        assertThat(service.findRelatedByTags(DOC_ID, 5)).isEmpty();
        verify(documentMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("findRelatedByTags：按标签重叠度计算置信度与命中信号（2/3 → 0.67）")
    void shouldComputeConfidenceAndSignals() {
        when(documentTagMapper.findTagIdsByDocumentId(DOC_ID)).thenReturn(List.of(10L, 20L, 30L));
        when(documentTagMapper.findDocumentIdsByTagId(10L)).thenReturn(List.of(DOC_ID, TARGET_DOC_ID));
        when(documentTagMapper.findDocumentIdsByTagId(20L)).thenReturn(List.of(TARGET_DOC_ID));
        when(documentTagMapper.findDocumentIdsByTagId(30L)).thenReturn(List.of(DOC_ID));
        final Document target = document(TARGET_DOC_ID);
        when(documentMapper.selectList(any())).thenReturn(List.of(target));

        final List<RelatedDocumentDTO> result = service.findRelatedByTags(DOC_ID, 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDocument()).isSameAs(target);
        final RelatedDocumentDTO.RecommendationReason reason = result.get(0).getRecommendationReason();
        assertThat(reason.getAlgorithm()).isEqualTo("tag_overlap");
        assertThat(reason.getMatchedSignals()).containsExactly("tag:10", "tag:20");
        assertThat(reason.getConfidenceScore()).isEqualTo(0.67);
    }

    @Test
    @DisplayName("findRelatedByTags：底层异常被吞并返回空列表")
    void shouldReturnEmptyWhenTagQueryFails() {
        when(documentTagMapper.findTagIdsByDocumentId(DOC_ID)).thenThrow(new RuntimeException("db down"));

        assertThat(service.findRelatedByTags(DOC_ID, 5)).isEmpty();
    }
}
