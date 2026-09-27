package com.promanage.service.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promanage.common.result.PageResult;
import com.promanage.service.ISearchService;
import com.promanage.service.dto.SearchResultDTO;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DatabaseSearchBackendTest {

  private static final String KEYWORD = "alpha";
  private static final Long ORG_ID = 1L;

  @Mock
  private DocumentMapper documentMapper;

  @Mock
  private ProjectMapper projectMapper;

  @Mock
  private TaskMapper taskMapper;

  private DatabaseSearchBackend backend;

  @BeforeEach
  void setUp() {
    backend = new DatabaseSearchBackend(documentMapper, projectMapper, taskMapper);
  }

  @Test
  @DisplayName("globalSearch paginates once after merging database result types")
  void globalSearch_paginatesAfterMergingResultTypes() {
    stubDocumentRows(List.of(row(1L), row(2L), row(3L), row(4L)));
    stubProjectRows(List.of(row(101L), row(102L)));
    stubTaskRows(List.of(row(201L)));

    PageResult<ISearchService.SearchResult> result =
        backend.globalSearch(KEYWORD, "all", List.of(), 2, 2, ORG_ID);

    assertThat(result.getTotal()).isEqualTo(7L);
    assertThat(result.getList())
        .extracting(ISearchService.SearchResult::getType, ISearchService.SearchResult::getId)
        .containsExactly(tuple("document", 3L), tuple("document", 4L));

    verify(documentMapper).searchDocuments(eq(KEYWORD), isNull(), eq(0), eq(4), eq(ORG_ID));
    verify(projectMapper).searchProjects(eq(KEYWORD), eq(0), eq(4), eq(ORG_ID));
    verify(taskMapper).searchTasks(eq(KEYWORD), isNull(), eq(0), eq(4), eq(ORG_ID));
  }

  private void stubDocumentRows(List<SearchResultDTO> rows) {
    when(documentMapper.countSearchDocuments(KEYWORD, null, ORG_ID)).thenReturn((long) rows.size());
    when(documentMapper.searchDocuments(eq(KEYWORD), isNull(), anyInt(), anyInt(), eq(ORG_ID)))
        .thenAnswer(invocation -> slice(rows, invocation.getArgument(2), invocation.getArgument(3)));
  }

  private void stubProjectRows(List<SearchResultDTO> rows) {
    when(projectMapper.countSearchProjects(KEYWORD, ORG_ID)).thenReturn((long) rows.size());
    when(projectMapper.searchProjects(eq(KEYWORD), anyInt(), anyInt(), eq(ORG_ID)))
        .thenAnswer(invocation -> slice(rows, invocation.getArgument(1), invocation.getArgument(2)));
  }

  private void stubTaskRows(List<SearchResultDTO> rows) {
    when(taskMapper.countSearchTasks(KEYWORD, null, ORG_ID)).thenReturn((long) rows.size());
    when(taskMapper.searchTasks(eq(KEYWORD), isNull(), anyInt(), anyInt(), eq(ORG_ID)))
        .thenAnswer(invocation -> slice(rows, invocation.getArgument(2), invocation.getArgument(3)));
  }

  private static List<SearchResultDTO> slice(List<SearchResultDTO> rows, Integer offset, Integer limit) {
    int start = Math.min(offset, rows.size());
    int end = Math.min(start + limit, rows.size());
    return rows.subList(start, end);
  }

  private static SearchResultDTO row(Long id) {
    SearchResultDTO row = new SearchResultDTO();
    row.setId(id);
    row.setTitle("Result " + id);
    row.setContent("alpha content " + id);
    row.setCreatorName("tester");
    row.setAssigneeName("tester");
    return row;
  }
}
