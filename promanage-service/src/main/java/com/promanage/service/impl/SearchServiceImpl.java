package com.promanage.service.impl;

import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.tenant.TenantContext;
import com.promanage.service.dto.SearchResultDTO;
import com.promanage.service.dto.response.SearchSuggestionResponse;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.search.DatabaseSearchBackend;
import com.promanage.service.search.ElasticsearchSearchBackend;
import com.promanage.service.search.SearchBackend;
import com.promanage.service.ISearchService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 搜索服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchServiceImpl implements ISearchService {

  private final DatabaseSearchBackend databaseBackend;
  private final Optional<ElasticsearchSearchBackend> esBackend;
  private final DocumentMapper documentMapper;
  private final ProjectMapper projectMapper;
  private final TaskMapper taskMapper;

  private SearchBackend activeBackend() {
    return esBackend.filter(ElasticsearchSearchBackend::isAvailable).map(b -> (SearchBackend) b)
        .orElse(databaseBackend);
  }

  @Override
  @Transactional(readOnly = true)
  public PageResult<SearchResult> globalSearch(String keyword, String types, String projectIds,
                                               Integer page, Integer pageSize) {
    // SP-2 S1 fail-closed：无租户上下文禁止搜索
    Long organizationId = TenantContext.requireTenantId();
    List<Long> selectedProjectIds = parseProjectIds(projectIds);
    return activeBackend().globalSearch(keyword, types, selectedProjectIds, page, pageSize, organizationId);
  }

  @Override
  public PageResult<SearchResult> searchDocuments(String keyword, Long projectId,
                                                  Integer page, Integer pageSize) {
    // SP-2 S1 fail-closed：无租户上下文禁止搜索
    Long organizationId = TenantContext.requireTenantId();
    return activeBackend().searchDocuments(keyword, projectId, page, pageSize, organizationId);
  }

  @Override
  public PageResult<SearchResult> searchProjects(String keyword, Integer page, Integer pageSize) {
    // SP-2 S1 fail-closed：无租户上下文禁止搜索
    Long organizationId = TenantContext.requireTenantId();
    if (!StringUtils.hasText(keyword)) {
      return PageResult.of(List.of(), 0L, page, pageSize);
    }

    List<SearchResultDTO> projects = projectMapper.searchProjects(
        keyword, (page - 1) * pageSize, pageSize, organizationId);
    Long total = projectMapper.countSearchProjects(keyword, organizationId);

    List<SearchResult> results = projects.stream().map(proj -> {
      String highlightedContent = highlightContent(proj.getContent(), keyword);
      return new SearchResult(
          "project",
          proj.getId(),
          proj.getTitle(),
          proj.getContent(),
          highlightedContent,
          proj.getCreatorName(),
          proj.getCreateTime() != null ? proj.getCreateTime().toString() : null,
          proj.getUpdateTime() != null ? proj.getUpdateTime().toString() : null,
          null,
          null
      );
    }).collect(Collectors.toList());

    return PageResult.of(results, total, page, pageSize);
  }

  @Override
  public PageResult<SearchResult> searchTasks(String keyword, Long projectId,
                                              Integer page, Integer pageSize) {
    // SP-2 S1 fail-closed：无租户上下文禁止搜索
    Long organizationId = TenantContext.requireTenantId();
    if (!StringUtils.hasText(keyword)) {
      return PageResult.of(List.of(), 0L, page, pageSize);
    }

    List<SearchResultDTO> tasks = taskMapper.searchTasks(
        keyword, projectId, (page - 1) * pageSize, pageSize, organizationId);
    Long total = taskMapper.countSearchTasks(keyword, projectId, organizationId);

    List<SearchResult> results = tasks.stream().map(task -> {
      String highlightedContent = highlightContent(task.getContent(), keyword);
      return new SearchResult(
          "task",
          task.getId(),
          task.getTitle(),
          task.getContent(),
          highlightedContent,
          task.getAssigneeName(),
          task.getCreateTime() != null ? task.getCreateTime().toString() : null,
          task.getUpdateTime() != null ? task.getUpdateTime().toString() : null,
          task.getProjectId(),
          task.getProjectName()
      );
    }).collect(Collectors.toList());

    return PageResult.of(results, total, page, pageSize);
  }

  @Override
  public List<SearchSuggestionResponse> getSearchSuggestions(String keyword, String types,
                                                               Long projectId, Integer limit) {
    // SP-2 S1 fail-closed：搜索建议同样按租户隔离,无租户上下文禁止
    Long organizationId = TenantContext.requireTenantId();
    if (!StringUtils.hasText(keyword) || keyword.length() < 2) {
      return new ArrayList<>();
    }

    int maxSize = limit == null || limit < 1 ? 10 : limit;
    Set<String> selectedTypes = parseTypes(types);
    List<SearchSuggestionResponse> suggestions = new ArrayList<>();

    if (selectedTypes.contains("document")) {
      suggestions.addAll(documentMapper.getDistinctTitlesByKeyword(keyword, organizationId).stream()
          .map(title -> new SearchSuggestionResponse(title, "document", 1.0d,
              projectId == null ? null : "project:" + projectId))
          .toList());
    }

    if (selectedTypes.contains("project")) {
      suggestions.addAll(projectMapper.getDistinctNamesByKeyword(keyword, organizationId).stream()
          .map(name -> new SearchSuggestionResponse(name, "project", 0.9d, null))
          .toList());
    }

    if (selectedTypes.contains("task")) {
      suggestions.addAll(taskMapper.getDistinctTitlesByKeyword(keyword, organizationId).stream()
          .map(title -> new SearchSuggestionResponse(title, "task", 0.8d,
              projectId == null ? null : "project:" + projectId))
          .toList());
    }

    return suggestions.stream()
        .collect(Collectors.toMap(
            suggestion -> suggestion.type() + "::" + suggestion.text(),
            suggestion -> suggestion,
            (first, ignored) -> first,
            LinkedHashMap::new
        ))
        .values()
        .stream()
        .limit(maxSize)
        .collect(Collectors.toList());
  }

  private Set<String> parseTypes(String types) {
    if (!StringUtils.hasText(types) || "all".equalsIgnoreCase(types.trim())) {
      return new LinkedHashSet<>(List.of("document", "project", "task"));
    }
    return Arrays.stream(types.split(","))
        .map(String::trim)
        .filter(StringUtils::hasText)
        .map(value -> value.toLowerCase(Locale.ROOT))
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }

  private List<Long> parseProjectIds(String projectIds) {
    if (!StringUtils.hasText(projectIds)) {
      return List.of();
    }
    return Arrays.stream(projectIds.split(","))
        .map(String::trim)
        .filter(StringUtils::hasText)
        .map(Long::valueOf)
        .toList();
  }

  @Override
  public String highlightContent(String content, String keyword) {
    if (!StringUtils.hasText(content) || !StringUtils.hasText(keyword)) {
      return content;
    }

    String[] words = keyword.split("\\s+");
    String highlighted = content;

    for (String word : words) {
      if (StringUtils.hasText(word)) {
        highlighted = highlighted.replaceAll(
            "(?i)" + java.util.regex.Pattern.quote(word),
            "<mark>" + word + "</mark>"
        );
      }
    }

    return highlighted;
  }
}
