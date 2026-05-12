package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.result.PageResult;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Tag;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.mapper.TagMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M9 RED phase: Tests for DocumentSearchService tag filtering.
 * <p>
 * These tests require the GREEN phase to compile and pass:
 * <ol>
 *   <li>TagMapper and DocumentTagMapper must be added as constructor dependencies</li>
 *   <li>searchDocuments() must parse tags, resolve tag IDs, and add an IN clause</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentSearchService - 文档搜索服务测试")
class DocumentSearchServiceTest {

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private TagMapper tagMapper;

    @Mock
    private DocumentTagMapper documentTagMapper;

    @InjectMocks
    private DocumentSearchService documentSearchService;

    @Captor
    private ArgumentCaptor<LambdaQueryWrapper<Document>> queryWrapperCaptor;

    private Document doc1;
    private Document doc2;
    private Document doc3;
    private Tag javaTag;
    private Tag springTag;

    @BeforeEach
    void setUp() {
        doc1 = new Document();
        doc1.setId(1L);
        doc1.setTitle("Java 入门指南");
        doc1.setProjectId(10L);

        doc2 = new Document();
        doc2.setId(2L);
        doc2.setTitle("Spring Boot 实战");
        doc2.setProjectId(10L);

        doc3 = new Document();
        doc3.setId(3L);
        doc3.setTitle("Python 数据分析");
        doc3.setProjectId(10L);

        javaTag = new Tag();
        javaTag.setId(100L);
        javaTag.setName("java");

        springTag = new Tag();
        springTag.setId(101L);
        springTag.setName("spring");
    }

    // ---------------------------------------------------------------
    // Tag filtering tests (M9)
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("标签过滤 (tags)")
    class TagFilteringTests {

        @Test
        @DisplayName("shouldFilterByTags_whenTagsParamProvided - 按 tags 过滤只返回匹配文档")
        void shouldFilterByTags_whenTagsParamProvided() {
            // Given: request with tags="java,spring" in project 10
            DocumentSearchRequest request = new DocumentSearchRequest();
            request.setPage(1);
            request.setPageSize(10);
            request.setProjectId(10L);
            request.setTags("java,spring");

            // TagMapper resolves tag names to IDs
            when(tagMapper.findByName("java", 10L)).thenReturn(javaTag);
            when(tagMapper.findByName("spring", 10L)).thenReturn(springTag);

            // DocumentTagMapper returns document IDs for each tag
            when(documentTagMapper.findDocumentIdsByTagId(100L)).thenReturn(List.of(1L, 2L));
            when(documentTagMapper.findDocumentIdsByTagId(101L)).thenReturn(List.of(2L));

            // DocumentMapper returns only doc2 (intersection of tag matches)
            Page<Document> pageResult = new Page<>(1, 10);
            pageResult.setRecords(List.of(doc2));
            pageResult.setTotal(1);
            when(documentMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                    .thenReturn(pageResult);

            // When
            PageResult<Document> result = documentSearchService.searchDocuments(request);

            // Then: only doc2 (matched by both tags) is returned
            assertThat(result).isNotNull();
            assertThat(result.getList()).hasSize(1);
            assertThat(result.getList().get(0).getId()).isEqualTo(2L);
            assertThat(result.getTotal()).isEqualTo(1L);

            // Verify tag lookups were called for each tag name
            verify(tagMapper).findByName("java", 10L);
            verify(tagMapper).findByName("spring", 10L);

            // Verify document IDs were fetched for each resolved tag
            verify(documentTagMapper).findDocumentIdsByTagId(100L);
            verify(documentTagMapper).findDocumentIdsByTagId(101L);
        }

        @Test
        @DisplayName("shouldNotFilterByTags_whenTagsParamIsEmpty - tags 为空时不添加标签过滤条件")
        void shouldNotFilterByTags_whenTagsParamIsEmpty() {
            // Given: request with no tags
            DocumentSearchRequest request = new DocumentSearchRequest();
            request.setPage(1);
            request.setPageSize(10);
            request.setProjectId(10L);
            request.setTags(null);

            Page<Document> pageResult = new Page<>(1, 10);
            pageResult.setRecords(List.of(doc1, doc2, doc3));
            pageResult.setTotal(3);
            when(documentMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                    .thenReturn(pageResult);

            // When
            PageResult<Document> result = documentSearchService.searchDocuments(request);

            // Then: all documents returned, tag mappers never called
            assertThat(result).isNotNull();
            assertThat(result.getList()).hasSize(3);
            assertThat(result.getTotal()).isEqualTo(3L);

            verify(tagMapper, never()).findByName(any(), any());
            verify(documentTagMapper, never()).findDocumentIdsByTagId(any());
        }

        @Test
        @DisplayName("shouldNotFilterByTags_whenTagsParamIsBlank - tags 为空白字符串时不添加标签过滤条件")
        void shouldNotFilterByTags_whenTagsParamIsBlank() {
            // Given: request with blank tags
            DocumentSearchRequest request = new DocumentSearchRequest();
            request.setPage(1);
            request.setPageSize(10);
            request.setTags("   ");

            Page<Document> pageResult = new Page<>(1, 10);
            pageResult.setRecords(List.of(doc1));
            pageResult.setTotal(1);
            when(documentMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                    .thenReturn(pageResult);

            // When
            PageResult<Document> result = documentSearchService.searchDocuments(request);

            // Then: no tag filtering applied
            assertThat(result).isNotNull();
            assertThat(result.getList()).hasSize(1);

            verify(tagMapper, never()).findByName(any(), any());
            verify(documentTagMapper, never()).findDocumentIdsByTagId(any());
        }

        @Test
        @DisplayName("shouldReturnEmpty_whenNoDocumentsMatchTags - 提供的 tags 没有匹配文档时返回空结果")
        void shouldReturnEmpty_whenNoDocumentsMatchTags() {
            // Given: request with tags that exist but have no associated documents
            DocumentSearchRequest request = new DocumentSearchRequest();
            request.setPage(1);
            request.setPageSize(10);
            request.setProjectId(10L);
            request.setTags("nonexistent");

            Tag unknownTag = new Tag();
            unknownTag.setId(999L);
            unknownTag.setName("nonexistent");
            when(tagMapper.findByName("nonexistent", 10L)).thenReturn(unknownTag);
            when(documentTagMapper.findDocumentIdsByTagId(999L)).thenReturn(List.of());

            Page<Document> pageResult = new Page<>(1, 10);
            pageResult.setRecords(List.of());
            pageResult.setTotal(0);
            when(documentMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                    .thenReturn(pageResult);

            // When
            PageResult<Document> result = documentSearchService.searchDocuments(request);

            // Then: empty result
            assertThat(result).isNotNull();
            assertThat(result.getList()).isEmpty();
            assertThat(result.getTotal()).isEqualTo(0L);
        }

        @Test
        @DisplayName("shouldApplyTagFilterWithOtherFilters_whenCombined - tags 过滤与其他条件组合使用")
        void shouldApplyTagFilterWithOtherFilters_whenCombined() {
            // Given: request with projectId + keyword + tags
            DocumentSearchRequest request = new DocumentSearchRequest();
            request.setPage(1);
            request.setPageSize(10);
            request.setProjectId(10L);
            request.setKeyword("Java");
            request.setTags("java");

            when(tagMapper.findByName("java", 10L)).thenReturn(javaTag);
            when(documentTagMapper.findDocumentIdsByTagId(100L)).thenReturn(List.of(1L));

            Page<Document> pageResult = new Page<>(1, 10);
            pageResult.setRecords(List.of(doc1));
            pageResult.setTotal(1);
            when(documentMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                    .thenReturn(pageResult);

            // When
            PageResult<Document> result = documentSearchService.searchDocuments(request);

            // Then: result respects both keyword and tag filters
            assertThat(result).isNotNull();
            assertThat(result.getList()).hasSize(1);
            assertThat(result.getList().get(0).getTitle()).contains("Java");
            assertThat(result.getTotal()).isEqualTo(1L);

            // Verify tag lookup was still called
            verify(tagMapper).findByName("java", 10L);
            verify(documentTagMapper).findDocumentIdsByTagId(100L);
        }
    }
}
