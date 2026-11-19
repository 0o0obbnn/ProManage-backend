package com.promanage.service.search;

import com.promanage.common.result.PageResult;
import com.promanage.service.dto.SearchResultDTO;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.ISearchService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Database-backed search backend that delegates to existing MyBatis mappers.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DatabaseSearchBackend implements SearchBackend {

  private final DocumentMapper documentMapper;
  private final ProjectMapper projectMapper;
  private final TaskMapper taskMapper;

  @Override
  public PageResult<ISearchService.SearchResult> globalSearch(
      final String keyword, final String types, final List<Long> projectIds, final Integer page, final Integer pageSize,
      final Long organizationId) {
    if (!StringUtils.hasText(keyword)) {
      return PageResult.of(new ArrayList<>(), 0L, page, pageSize);
    }

    final Set<String> selectedTypes = parseTypes(types);
    final List<ISearchService.SearchResult> allResults = new ArrayList<>();
    long totalCount = 0;
    final int startIndex = (page - 1) * pageSize;
    final int mergedFetchLimit = startIndex + pageSize;

    if (selectedTypes.contains("document")) {
      if (projectIds == null || projectIds.isEmpty()) {
        final PageResult<ISearchService.SearchResult> docResults =
            searchDocuments(keyword, null, 1, mergedFetchLimit, organizationId);
        allResults.addAll(docResults.getList());
        totalCount += docResults.getTotal();
      } else {
        for (final Long projectId : projectIds) {
          final PageResult<ISearchService.SearchResult> docResults =
              searchDocuments(keyword, projectId, 1, mergedFetchLimit, organizationId);
          allResults.addAll(docResults.getList());
          totalCount += docResults.getTotal();
        }
      }
    }

    if (selectedTypes.contains("project")) {
      final PageResult<ISearchService.SearchResult> projResults =
          searchProjects(keyword, 1, mergedFetchLimit, organizationId);
      allResults.addAll(projResults.getList());
      totalCount += projResults.getTotal();
    }

    if (selectedTypes.contains("task")) {
      if (projectIds == null || projectIds.isEmpty()) {
        final PageResult<ISearchService.SearchResult> taskResults =
            searchTasks(keyword, null, 1, mergedFetchLimit, organizationId);
        allResults.addAll(taskResults.getList());
        totalCount += taskResults.getTotal();
      } else {
        for (final Long projectId : projectIds) {
          final PageResult<ISearchService.SearchResult> taskResults =
              searchTasks(keyword, projectId, 1, mergedFetchLimit, organizationId);
          allResults.addAll(taskResults.getList());
          totalCount += taskResults.getTotal();
        }
      }
    }

    final int endIndex = Math.min(startIndex + pageSize, allResults.size());

    List<ISearchService.SearchResult> pageResults = new ArrayList<>();
    if (startIndex < allResults.size()) {
      pageResults = allResults.subList(startIndex, endIndex);
    }

    return PageResult.of(pageResults, totalCount, page, pageSize);
  }

  @Override
  public PageResult<ISearchService.SearchResult> searchDocuments(
      final String keyword, final Long projectId, final Integer page, final Integer pageSize, final Long organizationId) {
    if (!StringUtils.hasText(keyword)) {
      return PageResult.of(new ArrayList<>(), 0L, page, pageSize);
    }

    final List<SearchResultDTO> documents =
        documentMapper.searchDocuments(keyword, projectId, (page - 1) * pageSize, pageSize, organizationId);
    final Long total = documentMapper.countSearchDocuments(keyword, projectId, organizationId);

    final List<ISearchService.SearchResult> results =
        documents.stream()
            .map(
                doc ->
                    new ISearchService.SearchResult(
                        "document",
                        doc.getId(),
                        doc.getTitle(),
                        doc.getContent(),
                        highlightContent(doc.getContent(), keyword),
                        doc.getCreatorName(),
                        doc.getCreateTime() != null ? doc.getCreateTime().toString() : null,
                        doc.getUpdateTime() != null ? doc.getUpdateTime().toString() : null,
                        doc.getProjectId(),
                        doc.getProjectName()))
            .collect(Collectors.toList());

    return PageResult.of(results, total, page, pageSize);
  }

  private PageResult<ISearchService.SearchResult> searchProjects(
      final String keyword, final Integer page, final Integer pageSize, final Long organizationId) {
    final List<SearchResultDTO> projects =
        projectMapper.searchProjects(keyword, (page - 1) * pageSize, pageSize, organizationId);
    final Long total = projectMapper.countSearchProjects(keyword, organizationId);

    final List<ISearchService.SearchResult> results =
        projects.stream()
            .map(
                proj ->
                    new ISearchService.SearchResult(
                        "project",
                        proj.getId(),
                        proj.getTitle(),
                        proj.getContent(),
                        highlightContent(proj.getContent(), keyword),
                        proj.getCreatorName(),
                        proj.getCreateTime() != null ? proj.getCreateTime().toString() : null,
                        proj.getUpdateTime() != null ? proj.getUpdateTime().toString() : null,
                        null,
                        null))
            .collect(Collectors.toList());

    return PageResult.of(results, total, page, pageSize);
  }

  private PageResult<ISearchService.SearchResult> searchTasks(
      final String keyword, final Long projectId, final Integer page, final Integer pageSize, final Long organizationId) {
    final List<SearchResultDTO> tasks =
        taskMapper.searchTasks(keyword, projectId, (page - 1) * pageSize, pageSize, organizationId);
    final Long total = taskMapper.countSearchTasks(keyword, projectId, organizationId);

    final List<ISearchService.SearchResult> results =
        tasks.stream()
            .map(
                task ->
                    new ISearchService.SearchResult(
                        "task",
                        task.getId(),
                        task.getTitle(),
                        task.getContent(),
                        highlightContent(task.getContent(), keyword),
                        task.getAssigneeName(),
                        task.getCreateTime() != null ? task.getCreateTime().toString() : null,
                        task.getUpdateTime() != null ? task.getUpdateTime().toString() : null,
                        task.getProjectId(),
                        task.getProjectName()))
            .collect(Collectors.toList());

    return PageResult.of(results, total, page, pageSize);
  }

  @Override
  public boolean isAvailable() {
    return true;
  }

  private Set<String> parseTypes(final String types) {
    if (!StringUtils.hasText(types) || "all".equalsIgnoreCase(types.trim())) {
      return new LinkedHashSet<>(List.of("document", "project", "task"));
    }
    return java.util.Arrays.stream(types.split(","))
        .map(String::trim)
        .filter(StringUtils::hasText)
        .map(value -> value.toLowerCase(Locale.ROOT))
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }

  private String highlightContent(final String content, final String keyword) {
    if (!StringUtils.hasText(content) || !StringUtils.hasText(keyword)) {
      return content;
    }
    final String[] words = keyword.split("\\s+");
    String highlighted = content;
    for (final String word : words) {
      if (StringUtils.hasText(word)) {
        highlighted =
            highlighted.replaceAll(
                "(?i)" + java.util.regex.Pattern.quote(word), "<mark>" + word + "</mark>");
      }
    }
    return highlighted;
  }
}
