package com.promanage.service.impl;

import com.promanage.common.result.PageResult;
import com.promanage.service.dto.SearchResultDTO;
import com.promanage.service.dto.response.SearchSuggestionResponse;
import com.promanage.service.service.ISearchService;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 搜索服务实现类
 */
@Slf4j
@Service
public class SearchServiceImpl implements ISearchService {
    
    @Autowired
    private DocumentMapper documentMapper;
    
    @Autowired
    private ProjectMapper projectMapper;
    
    @Autowired
    private TaskMapper taskMapper;
    
    @Override
    @Transactional(readOnly = true)
    public PageResult<SearchResult> globalSearch(String keyword, String types, String projectIds,
                                                 Integer page, Integer pageSize) {
        if (!StringUtils.hasText(keyword)) {
            return PageResult.of(new ArrayList<>(), 0L, page, pageSize);
        }

        Set<String> selectedTypes = parseTypes(types);
        List<Long> selectedProjectIds = parseProjectIds(projectIds);
        List<SearchResult> allResults = new ArrayList<>();
        long totalCount = 0;

        if (selectedTypes.contains("document")) {
            if (selectedProjectIds.isEmpty()) {
                PageResult<SearchResult> docResults = searchDocuments(keyword, null, page, pageSize);
                allResults.addAll(docResults.getList());
                totalCount += docResults.getTotal();
            } else {
                for (Long projectId : selectedProjectIds) {
                    PageResult<SearchResult> docResults = searchDocuments(keyword, projectId, page, pageSize);
                    allResults.addAll(docResults.getList());
                    totalCount += docResults.getTotal();
                }
            }
        }

        if (selectedTypes.contains("project")) {
            PageResult<SearchResult> projResults = searchProjects(keyword, page, pageSize);
            allResults.addAll(projResults.getList());
            totalCount += projResults.getTotal();
        }

        if (selectedTypes.contains("task")) {
            if (selectedProjectIds.isEmpty()) {
                PageResult<SearchResult> taskResults = searchTasks(keyword, null, page, pageSize);
                allResults.addAll(taskResults.getList());
                totalCount += taskResults.getTotal();
            } else {
                for (Long projectId : selectedProjectIds) {
                    PageResult<SearchResult> taskResults = searchTasks(keyword, projectId, page, pageSize);
                    allResults.addAll(taskResults.getList());
                    totalCount += taskResults.getTotal();
                }
            }
        }

        int startIndex = (page - 1) * pageSize;
        int endIndex = Math.min(startIndex + pageSize, allResults.size());

        List<SearchResult> pageResults = new ArrayList<>();
        if (startIndex < allResults.size()) {
            pageResults = allResults.subList(startIndex, endIndex);
        }
        
        return PageResult.of(pageResults, totalCount, page, pageSize);
    }
    
    @Override
    public PageResult<SearchResult> searchDocuments(String keyword, Long projectId, 
                                                   Integer page, Integer pageSize) {
        if (!StringUtils.hasText(keyword)) {
            return PageResult.of(new ArrayList<>(), 0L, page, pageSize);
        }
        
        // 查询文档
        List<SearchResultDTO> documents = documentMapper.searchDocuments(
                keyword, projectId, (page - 1) * pageSize, pageSize);
        
        // 查询总数
        Long total = documentMapper.countSearchDocuments(keyword, projectId);
        
        // 转换为搜索结果
        List<SearchResult> results = documents.stream().map(doc -> {
            String highlightedContent = highlightContent(doc.getContent(), keyword);
            return new SearchResult(
                    "document", 
                    doc.getId(), 
                    doc.getTitle(), 
                    doc.getContent(),
                    highlightedContent,
                    doc.getCreatorName(),
                    doc.getCreateTime() != null ? doc.getCreateTime().toString() : null,
                    doc.getUpdateTime() != null ? doc.getUpdateTime().toString() : null,
                    doc.getProjectId(),
                    doc.getProjectName()
            );
        }).collect(Collectors.toList());
        
        return PageResult.of(results, total, page, pageSize);
    }
    
    @Override
    public PageResult<SearchResult> searchProjects(String keyword, Integer page, Integer pageSize) {
        if (!StringUtils.hasText(keyword)) {
            return PageResult.of(new ArrayList<>(), 0L, page, pageSize);
        }
        
        // 查询项目
        List<SearchResultDTO> projects = projectMapper.searchProjects(
                keyword, (page - 1) * pageSize, pageSize);
        
        // 查询总数
        Long total = projectMapper.countSearchProjects(keyword);
        
        // 转换为搜索结果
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
        if (!StringUtils.hasText(keyword)) {
            return PageResult.of(new ArrayList<>(), 0L, page, pageSize);
        }
        
        // 查询任务
        List<SearchResultDTO> tasks = taskMapper.searchTasks(
                keyword, projectId, (page - 1) * pageSize, pageSize);
        
        // 查询总数
        Long total = taskMapper.countSearchTasks(keyword, projectId);
        
        // 转换为搜索结果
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
    public List<SearchSuggestionResponse> getSearchSuggestions(String keyword, String types, Long projectId, Integer limit) {
        if (!StringUtils.hasText(keyword) || keyword.length() < 2) {
            return new ArrayList<>();
        }

        int maxSize = limit == null || limit < 1 ? 10 : limit;
        Set<String> selectedTypes = parseTypes(types);
        List<SearchSuggestionResponse> suggestions = new ArrayList<>();

        if (selectedTypes.contains("document")) {
            suggestions.addAll(documentMapper.getDistinctTitlesByKeyword(keyword).stream()
                    .map(title -> new SearchSuggestionResponse(title, "document", 1.0d,
                            projectId == null ? null : "project:" + projectId))
                    .toList());
        }

        if (selectedTypes.contains("project")) {
            suggestions.addAll(projectMapper.getDistinctNamesByKeyword(keyword).stream()
                    .map(name -> new SearchSuggestionResponse(name, "project", 0.9d, null))
                    .toList());
        }

        if (selectedTypes.contains("task")) {
            suggestions.addAll(taskMapper.getDistinctTitlesByKeyword(keyword).stream()
                    .map(title -> new SearchSuggestionResponse(title, "task", 0.8d,
                            projectId == null ? null : "project:" + projectId))
                    .toList());
        }

        return suggestions.stream()
                .collect(Collectors.toMap(
                        suggestion -> suggestion.type() + "::" + suggestion.text(),
                        suggestion -> suggestion,
                        (first, ignored) -> first,
                        java.util.LinkedHashMap::new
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
        return java.util.Arrays.stream(types.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private List<Long> parseProjectIds(String projectIds) {
        if (!StringUtils.hasText(projectIds)) {
            return List.of();
        }
        return java.util.Arrays.stream(projectIds.split(","))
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
        
        // 简单的关键词高亮实现
        String[] words = keyword.split("\\s+");
        String highlighted = content;
        
        for (String word : words) {
            if (StringUtils.hasText(word)) {
                // 使用正则表达式替换，忽略大小写
                highlighted = highlighted.replaceAll(
                        "(?i)" + java.util.regex.Pattern.quote(word), 
                        "<mark>" + word + "</mark>"
                );
            }
        }
        
        return highlighted;
    }
}
