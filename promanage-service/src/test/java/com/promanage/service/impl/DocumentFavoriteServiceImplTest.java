package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IDocumentService;
import com.promanage.service.entity.DocumentFavorite;
import com.promanage.service.mapper.DocumentFavoriteMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentFavoriteServiceImpl 单元测试")
class DocumentFavoriteServiceImplTest {

    private static final Long DOC_ID = 1L;
    private static final Long USER_ID = 2L;

    @Mock
    private DocumentFavoriteMapper documentFavoriteMapper;

    @Mock
    private IDocumentService documentService;

    @InjectMocks
    private DocumentFavoriteServiceImpl service;

    @Test
    @DisplayName("toggleFavorite：先做访问权限校验，再写入收藏记录（含 createdAt）")
    void shouldInsertFavoriteAfterAccessCheck() {
        when(documentFavoriteMapper.countByDocumentIdAndUserId(DOC_ID, USER_ID)).thenReturn(0);

        service.toggleFavorite(DOC_ID, USER_ID, true);

        verify(documentService).getById(DOC_ID, USER_ID, false);
        final ArgumentCaptor<DocumentFavorite> captor = ArgumentCaptor.forClass(DocumentFavorite.class);
        verify(documentFavoriteMapper).insert(captor.capture());
        final DocumentFavorite saved = captor.getValue();
        assertThat(saved.getDocumentId()).isEqualTo(DOC_ID);
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("toggleFavorite：重复收藏幂等，不重复插入")
    void shouldNotDuplicateFavorite() {
        when(documentFavoriteMapper.countByDocumentIdAndUserId(DOC_ID, USER_ID)).thenReturn(1);

        service.toggleFavorite(DOC_ID, USER_ID, true);

        verify(documentFavoriteMapper, never()).insert(any(DocumentFavorite.class));
    }

    @Test
    @DisplayName("toggleFavorite：取消收藏按文档与用户删除记录")
    void shouldDeleteOnUnfavorite() {
        when(documentFavoriteMapper.deleteByDocumentIdAndUserId(DOC_ID, USER_ID)).thenReturn(1);

        service.toggleFavorite(DOC_ID, USER_ID, false);

        verify(documentService).getById(DOC_ID, USER_ID, false);
        verify(documentFavoriteMapper).deleteByDocumentIdAndUserId(DOC_ID, USER_ID);
        verify(documentFavoriteMapper, never()).insert(any(DocumentFavorite.class));
    }

    @Test
    @DisplayName("toggleFavorite：无权访问时异常上抛且不触碰收藏表")
    void shouldPropagateAccessDenied() {
        when(documentService.getById(DOC_ID, USER_ID, false))
                .thenThrow(new BusinessException(ResultCode.FORBIDDEN, "无权访问该文档"));

        assertThatThrownBy(() -> service.toggleFavorite(DOC_ID, USER_ID, true))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权访问");

        verifyNoInteractions(documentFavoriteMapper);
    }

    @Test
    @DisplayName("toggleFavorite：取消不存在的收藏记录不抛异常")
    void shouldTolerateMissingFavoriteOnUnfavorite() {
        when(documentFavoriteMapper.deleteByDocumentIdAndUserId(DOC_ID, USER_ID)).thenReturn(0);

        service.toggleFavorite(DOC_ID, USER_ID, false);

        verify(documentFavoriteMapper).deleteByDocumentIdAndUserId(DOC_ID, USER_ID);
    }

    @Test
    @DisplayName("isFavorited：存在记录返回 true，无记录返回 false")
    void shouldReportFavoriteState() {
        when(documentFavoriteMapper.countByDocumentIdAndUserId(DOC_ID, USER_ID)).thenReturn(3);

        assertThat(service.isFavorited(DOC_ID, USER_ID)).isTrue();

        when(documentFavoriteMapper.countByDocumentIdAndUserId(DOC_ID, USER_ID)).thenReturn(0);

        assertThat(service.isFavorited(DOC_ID, USER_ID)).isFalse();
    }

    @Test
    @DisplayName("isFavorited：底层异常降级为 false")
    void shouldDegradeToFalseOnCountFailure() {
        when(documentFavoriteMapper.countByDocumentIdAndUserId(DOC_ID, USER_ID))
                .thenThrow(new RuntimeException("db down"));

        assertThat(service.isFavorited(DOC_ID, USER_ID)).isFalse();
    }

    @Test
    @DisplayName("getFavoriteCount：返回统计值，异常降级为 0")
    void shouldReturnCountWithDegradation() {
        when(documentFavoriteMapper.countByDocumentId(DOC_ID)).thenReturn(5);

        assertThat(service.getFavoriteCount(DOC_ID)).isEqualTo(5);

        when(documentFavoriteMapper.countByDocumentId(DOC_ID)).thenThrow(new RuntimeException("db down"));

        assertThat(service.getFavoriteCount(DOC_ID)).isZero();
    }
}
