package com.promanage.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.tenant.TenantContext;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.search.DatabaseSearchBackend;
import com.promanage.service.search.ElasticsearchSearchBackend;
import com.promanage.service.ISearchService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SearchServiceImplTest {

    private static final Long ORG_ID = 1L;

    @Mock
    private DatabaseSearchBackend databaseBackend;

    @Mock
    private ElasticsearchSearchBackend esBackend;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private ProjectMapper projectMapper;

    @Mock
    private TaskMapper taskMapper;

    private SearchServiceImpl searchService;

    private MockedStatic<TenantContext> tenantContextMock;

    @BeforeEach
    void setUp() {
        searchService = new SearchServiceImpl(databaseBackend, Optional.of(esBackend),
                documentMapper, projectMapper, taskMapper);
        // SP-2 S1：默认提供租户上下文，避免每个测试重复 stub
        tenantContextMock = Mockito.mockStatic(TenantContext.class);
        tenantContextMock.when(TenantContext::requireTenantId).thenReturn(ORG_ID);
    }

    @AfterEach
    void tearDown() {
        tenantContextMock.close();
    }

    @Test
    @DisplayName("globalSearch uses Elasticsearch when available")
    void globalSearch_esAvailable_usesEsBackend() {
        when(esBackend.isAvailable()).thenReturn(true);
        PageResult<ISearchService.SearchResult> expected = PageResult.of(List.of(), 0L, 1, 20);
        when(esBackend.globalSearch("test", "all", List.of(), 1, 20, ORG_ID)).thenReturn(expected);

        var result = searchService.globalSearch("test", "all", "", 1, 20);

        assertThat(result).isEqualTo(expected);
        verify(esBackend).globalSearch("test", "all", List.of(), 1, 20, ORG_ID);
        verifyNoInteractions(databaseBackend);
    }

    @Test
    @DisplayName("globalSearch falls back to database when ES unavailable")
    void globalSearch_esUnavailable_usesDatabaseBackend() {
        when(esBackend.isAvailable()).thenReturn(false);
        PageResult<ISearchService.SearchResult> expected = PageResult.of(List.of(), 0L, 1, 20);
        when(databaseBackend.globalSearch("test", "all", List.of(), 1, 20, ORG_ID)).thenReturn(expected);

        var result = searchService.globalSearch("test", "all", "", 1, 20);

        assertThat(result).isEqualTo(expected);
        verify(databaseBackend).globalSearch("test", "all", List.of(), 1, 20, ORG_ID);
    }

    @Test
    @DisplayName("globalSearch falls back to database when ES not configured")
    void globalSearch_esNotConfigured_usesDatabaseBackend() {
        SearchServiceImpl serviceWithoutEs = new SearchServiceImpl(databaseBackend, Optional.empty(),
                documentMapper, projectMapper, taskMapper);
        PageResult<ISearchService.SearchResult> expected = PageResult.of(List.of(), 0L, 1, 20);
        when(databaseBackend.globalSearch("test", "all", List.of(), 1, 20, ORG_ID)).thenReturn(expected);

        var result = serviceWithoutEs.globalSearch("test", "all", "", 1, 20);

        assertThat(result).isEqualTo(expected);
    }

    @Test
    @DisplayName("searchDocuments uses Elasticsearch when available")
    void searchDocuments_esAvailable_usesEsBackend() {
        when(esBackend.isAvailable()).thenReturn(true);
        PageResult<ISearchService.SearchResult> expected = PageResult.of(List.of(), 0L, 1, 20);
        when(esBackend.searchDocuments("test", 1L, 1, 20, ORG_ID)).thenReturn(expected);

        var result = searchService.searchDocuments("test", 1L, 1, 20);

        assertThat(result).isEqualTo(expected);
        verify(esBackend).searchDocuments("test", 1L, 1, 20, ORG_ID);
    }

    @Test
    @DisplayName("parseProjectIds splits comma-separated string")
    void parseProjectIds_splitsCorrectly() {
        when(esBackend.isAvailable()).thenReturn(false);
        when(databaseBackend.globalSearch(any(), any(), any(), any(), any(), eq(ORG_ID)))
                .thenReturn(PageResult.of(List.of(), 0L, 1, 20));

        searchService.globalSearch("test", "all", "1,2,3", 1, 20);

        verify(databaseBackend).globalSearch(eq("test"), eq("all"), eq(List.of(1L, 2L, 3L)), eq(1), eq(20), eq(ORG_ID));
    }

    // ===== SP-2 S1 租户隔离新增测试 =====

    @Test
    @DisplayName("searchProjects passes organizationId from TenantContext to projectMapper")
    void searchProjects_passesOrganizationIdToMapper() {
        when(projectMapper.searchProjects(any(), any(), any(), eq(ORG_ID))).thenReturn(List.of());
        when(projectMapper.countSearchProjects(any(), eq(ORG_ID))).thenReturn(0L);

        searchService.searchProjects("alpha", 1, 20);

        verify(projectMapper).searchProjects(eq("alpha"), eq(0), eq(20), eq(ORG_ID));
        verify(projectMapper).countSearchProjects(eq("alpha"), eq(ORG_ID));
    }

    @Test
    @DisplayName("searchProjects throws when tenant context missing (fail-closed)")
    void searchProjects_noTenantContext_throws() {
        // 覆盖默认 stub：requireTenantId 抛异常
        tenantContextMock.when(TenantContext::requireTenantId)
                .thenThrow(new IllegalStateException("Tenant ID not set in current context"));

        assertThatThrownBy(() -> searchService.searchProjects("alpha", 1, 20))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Tenant ID not set");

        verifyNoInteractions(projectMapper);
    }
}
