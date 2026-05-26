package com.promanage.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promanage.common.result.PageResult;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.search.DatabaseSearchBackend;
import com.promanage.service.search.ElasticsearchSearchBackend;
import com.promanage.service.service.ISearchService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SearchServiceImplTest {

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

    @BeforeEach
    void setUp() {
        searchService = new SearchServiceImpl(databaseBackend, Optional.of(esBackend),
                documentMapper, projectMapper, taskMapper);
    }

    @Test
    @DisplayName("globalSearch uses Elasticsearch when available")
    void globalSearch_esAvailable_usesEsBackend() {
        when(esBackend.isAvailable()).thenReturn(true);
        PageResult<ISearchService.SearchResult> expected = PageResult.of(List.of(), 0L, 1, 20);
        when(esBackend.globalSearch("test", "all", List.of(), 1, 20)).thenReturn(expected);

        var result = searchService.globalSearch("test", "all", "", 1, 20);

        assertThat(result).isEqualTo(expected);
        verify(esBackend).globalSearch("test", "all", List.of(), 1, 20);
        verifyNoInteractions(databaseBackend);
    }

    @Test
    @DisplayName("globalSearch falls back to database when ES unavailable")
    void globalSearch_esUnavailable_usesDatabaseBackend() {
        when(esBackend.isAvailable()).thenReturn(false);
        PageResult<ISearchService.SearchResult> expected = PageResult.of(List.of(), 0L, 1, 20);
        when(databaseBackend.globalSearch("test", "all", List.of(), 1, 20)).thenReturn(expected);

        var result = searchService.globalSearch("test", "all", "", 1, 20);

        assertThat(result).isEqualTo(expected);
        verify(databaseBackend).globalSearch("test", "all", List.of(), 1, 20);
    }

    @Test
    @DisplayName("globalSearch falls back to database when ES not configured")
    void globalSearch_esNotConfigured_usesDatabaseBackend() {
        SearchServiceImpl serviceWithoutEs = new SearchServiceImpl(databaseBackend, Optional.empty(),
                documentMapper, projectMapper, taskMapper);
        PageResult<ISearchService.SearchResult> expected = PageResult.of(List.of(), 0L, 1, 20);
        when(databaseBackend.globalSearch("test", "all", List.of(), 1, 20)).thenReturn(expected);

        var result = serviceWithoutEs.globalSearch("test", "all", "", 1, 20);

        assertThat(result).isEqualTo(expected);
    }

    @Test
    @DisplayName("searchDocuments uses Elasticsearch when available")
    void searchDocuments_esAvailable_usesEsBackend() {
        when(esBackend.isAvailable()).thenReturn(true);
        PageResult<ISearchService.SearchResult> expected = PageResult.of(List.of(), 0L, 1, 20);
        when(esBackend.searchDocuments("test", 1L, 1, 20)).thenReturn(expected);

        var result = searchService.searchDocuments("test", 1L, 1, 20);

        assertThat(result).isEqualTo(expected);
        verify(esBackend).searchDocuments("test", 1L, 1, 20);
    }

    @Test
    @DisplayName("parseProjectIds splits comma-separated string")
    void parseProjectIds_splitsCorrectly() {
        when(esBackend.isAvailable()).thenReturn(false);
        when(databaseBackend.globalSearch(any(), any(), any(), any(), any()))
                .thenReturn(PageResult.of(List.of(), 0L, 1, 20));

        searchService.globalSearch("test", "all", "1,2,3", 1, 20);

        verify(databaseBackend).globalSearch(eq("test"), eq("all"), eq(List.of(1L, 2L, 3L)), eq(1), eq(20));
    }
}
