package com.promanage.api.controller;

import com.promanage.service.dto.SearchResponse;
import com.promanage.service.dto.response.SearchSuggestionResponse;
import com.promanage.api.dto.response.TaskResponse;
import com.promanage.api.dto.response.DocumentResponse;
import com.promanage.dto.ProjectDTO;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.Result;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.ISearchService;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.ITaskService;
import com.promanage.service.IDocumentService;
import com.promanage.service.IChangeRequestService;
import com.promanage.service.mapper.ProjectDtoMapper;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.domain.ResultCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 搜索控制器
 * <p>
 * 提供全局搜索、文档搜索、项目搜索、任务搜索等功能
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-06
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search")
@Tag(name = "搜索管理", description = "搜索相关接口")
@RequiredArgsConstructor
public class SearchController {

    private final ISearchService searchService;
    private final com.promanage.service.IProjectService projectService;
    private final ITaskService taskService;
    private final IDocumentService documentService;
    private final IChangeRequestService changeRequestService;
    private final ProjectDtoMapper projectDtoMapper;

    /**
     * 全局搜索
     *
     * @param q         搜索关键词
     * @param type      搜索类型 (document/project/task/all)
     * @param projectId 项目ID过滤
     * @param page      页码
     * @param size      每页大小
     * @return 搜索结果
     */
    @GetMapping
    @PreAuthorize("hasAuthority('search:read')")
    @Operation(summary = "全局搜索", description = "在文档、项目、任务中进行全局搜索")
    public Result<PageResult<SearchResponse>> globalSearch(
            @Parameter(description = "搜索关键词", required = false) @RequestParam(required = false) final String q,
            @Parameter(description = "搜索关键词别名") @RequestParam(required = false) final String keyword,
            @Parameter(description = "搜索类型") @RequestParam(required = false) final String type,
            @Parameter(description = "搜索类型列表，逗号分隔") @RequestParam(name = "types", required = false) final String types,
            @Parameter(description = "项目ID") @RequestParam(required = false) final Long projectId,
            @Parameter(description = "项目ID列表，逗号分隔") @RequestParam(name = "project_ids", required = false) final String projectIds,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") final Integer page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "20") final Integer size) {
        final String effectiveKeyword = StringUtils.hasText(q) ? q : keyword;
        if (!StringUtils.hasText(effectiveKeyword)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "搜索关键词不能为空");
        }

        final String effectiveTypes = StringUtils.hasText(types) ? types : type;
        final String effectiveProjectIds = StringUtils.hasText(projectIds)
                ? projectIds
                : projectId == null ? null : String.valueOf(projectId);

        log.info("全局搜索请求, q={}, types={}, projectIds={}, page={}, size={}",
                effectiveKeyword, effectiveTypes, effectiveProjectIds, page, size);
        
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(0L);
        if (projectId != null && !SecurityUtils.isAdmin()
                && !projectService.isProjectMember(projectId, currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权在指定的项目中搜索");
        }

        final PageResult<ISearchService.SearchResult> searchResults = searchService.globalSearch(effectiveKeyword, effectiveTypes, effectiveProjectIds, page, size);

        // 转换为响应DTO
        final List<SearchResponse> responseList = searchResults.getList().stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());

        final PageResult<SearchResponse> response = PageResult.of(
                responseList,
                searchResults.getTotal(),
                searchResults.getPage(),
                searchResults.getPageSize()
        );

        log.info("全局搜索完成, q={}, 结果数量={}", effectiveKeyword, responseList.size());
        return Result.success(response);
    }

    /**
     * 获取搜索建议
     *
     * @param q     搜索关键词
     * @param limit 返回数量限制
     * @return 搜索建议列表
     */
    @GetMapping("/suggestions")
    @PreAuthorize("hasAuthority('search:read')")
    @Operation(summary = "搜索建议", description = "根据关键词提供搜索建议")
    public Result<List<SearchSuggestionResponse>> getSuggestions(
            @Parameter(description = "搜索前缀", required = false) @RequestParam(name = "prefix", required = false) final String prefix,
            @Parameter(description = "搜索前缀别名") @RequestParam(name = "keyword", required = false) final String keyword,
            @Parameter(description = "搜索类型列表，逗号分隔") @RequestParam(name = "types", required = false) final String types,
            @Parameter(description = "项目ID") @RequestParam(name = "project_id", required = false) final Long projectId,
            @Parameter(description = "返回数量限制") @RequestParam(defaultValue = "10") final Integer limit) {
        final String effectivePrefix = StringUtils.hasText(prefix) ? prefix : keyword;
        if (!StringUtils.hasText(effectivePrefix)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "搜索前缀不能为空");
        }

        log.info("获取搜索建议请求, prefix={}, types={}, projectId={}, limit={}",
                effectivePrefix, types, projectId, limit);

        List<SearchSuggestionResponse> suggestions;
        try {
            suggestions = searchService.getSearchSuggestions(effectivePrefix, types, projectId, limit);
        } catch (Exception ex) {
            log.warn("搜索建议降级返回空列表, prefix={}, err={}", effectivePrefix, ex.getMessage());
            suggestions = List.of();
        }

        log.info("搜索建议获取完成, prefix={}, 建议数量={}", effectivePrefix, suggestions.size());
        return Result.success(suggestions);
    }

    /**
     * 搜索文档
     *
     * @param q         搜索关键词
     * @param projectId 项目ID过滤
     * @param page      页码
     * @param size      每页大小
     * @return 文档搜索结果
     */
    @GetMapping("/documents")
    @PreAuthorize("hasAuthority('search:read')")
    @Operation(summary = "搜索文档", description = "在文档中进行搜索")
    public Result<PageResult<DocumentResponse>> searchDocuments(
            @Parameter(description = "搜索关键词", required = true) @RequestParam final String q,
            @Parameter(description = "项目ID") @RequestParam(required = false) final Long projectId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") final Integer page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "20") final Integer size) {

        log.info("搜索文档请求, q={}, projectId={}, page={}, size={}", 
                q, projectId, page, size);
        
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(0L);
        if (projectId != null && !SecurityUtils.isAdmin()
                && !projectService.isProjectMember(projectId, currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权在指定的项目中搜索文档");
        }

        final PageResult<ISearchService.SearchResult> searchResults = searchService.searchDocuments(q, projectId, page, size);
        final PageResult<DocumentResponse> documents = convertSearchResultToDocumentPage(searchResults, currentUserId);

        log.info("文档搜索完成, q={}, 结果数量={}", q, documents.getList().size());
        return Result.success(documents);
    }

    /**
     * 搜索项目
     *
     * @param q    搜索关键词
     * @param page 页码
     * @param size 每页大小
     * @return 项目搜索结果
     */
    @GetMapping("/projects")
    @PreAuthorize("hasAuthority('search:read')")
    @Operation(summary = "搜索项目", description = "在项目中进行搜索")
    public Result<PageResult<ProjectDTO>> searchProjects(
            @Parameter(description = "搜索关键词", required = true) @RequestParam final String q,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") final Integer page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "20") final Integer size) {

        log.info("搜索项目请求, q={}, page={}, size={}", q, page, size);

        final PageResult<ISearchService.SearchResult> searchResults = searchService.searchProjects(q, page, size);
        final PageResult<ProjectDTO> projects = convertSearchResultToProjectPage(searchResults);

        log.info("项目搜索完成, q={}, 结果数量={}", q, projects.getList().size());
        return Result.success(projects);
    }

    /**
     * 搜索任务
     *
     * @param q         搜索关键词
     * @param projectId 项目ID过滤
     * @param page      页码
     * @param size      每页大小
     * @return 任务搜索结果
     */
    @GetMapping("/tasks")
    @PreAuthorize("hasAuthority('search:read')")
    @Operation(summary = "搜索任务", description = "在任务中进行搜索")
    public Result<PageResult<TaskResponse>> searchTasks(
            @Parameter(description = "搜索关键词", required = true) @RequestParam final String q,
            @Parameter(description = "项目ID") @RequestParam(required = false) final Long projectId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") final Integer page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "20") final Integer size) {

        log.info("搜索任务请求, q={}, projectId={}, page={}, size={}", 
                q, projectId, page, size);
        
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(0L);
        if (projectId != null && !SecurityUtils.isAdmin()
                && !projectService.isProjectMember(projectId, currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权在指定的项目中搜索任务");
        }

        final PageResult<ISearchService.SearchResult> searchResults = searchService.searchTasks(q, projectId, page, size);
        final PageResult<TaskResponse> tasks = convertSearchResultToTaskPage(searchResults);

        log.info("任务搜索完成, q={}, 结果数量={}", q, tasks.getList().size());
        return Result.success(tasks);
    }

    @GetMapping("/changes")
    @PreAuthorize("hasAuthority('search:read')")
    @Operation(summary = "变更搜索（兼容路径）")
    public Result<Map<String, Object>> searchChanges(
            @RequestParam(required = false) final String keyword,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "10") final Integer pageSize,
            @RequestParam(required = false) final String status) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        final String normalizedKeyword = keyword == null ? "" : keyword.trim();

        final PageResult<ChangeRequest> source = changeRequestService.listChangeRequestsByUser(userId, page, pageSize, status);
        final List<Map<String, Object>> list = source.getList().stream()
                .filter(change -> normalizedKeyword.isEmpty()
                        || (change.getTitle() != null && change.getTitle().contains(normalizedKeyword))
                        || (change.getDescription() != null && change.getDescription().contains(normalizedKeyword)))
                .map(change -> toChangeSearchItem(change, normalizedKeyword))
                .collect(Collectors.toList());

        final Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", list);
        data.put("total", source.getTotal());
        data.put("page", source.getPage());
        data.put("pageSize", source.getPageSize());
        data.put("totalPages", source.getTotalPages());
        return Result.success(data);
    }

    /**
     * 将搜索结果转换为响应DTO
     *
     * @param searchResult 搜索结果
     * @return 响应DTO
     */
    private SearchResponse convertToResponse(final ISearchService.SearchResult searchResult) {
        final SearchResponse response = new SearchResponse();
        response.setType(searchResult.getType());
        response.setId(searchResult.getId());
        response.setTitle(searchResult.getTitle());
        response.setContent(searchResult.getContent());
        response.setHighlightedContent(searchResult.getHighlightedContent());
        response.setLink(generateLink(searchResult));
        response.setProjectId(searchResult.getProjectId());
        response.setProjectName(searchResult.getProjectName());
        response.setCreatedAt(parseCreatedAt(searchResult));
        return response;
    }
    
    /**
     * 根据搜索结果类型生成链接
     *
     * @param searchResult 搜索结果
     * @return 链接地址
     */
    private String generateLink(final ISearchService.SearchResult searchResult) {
        final String type = searchResult.getType();
        final Long id = searchResult.getId();
        
        switch (type) {
            case "document":
                return "/documents/" + id;
            case "project":
                return "/projects/" + id;
            case "task":
                return "/tasks/" + id;
            default:
                return "#";
        }
    }
    
    /**
     * 解析创建时间
     *
     * @param searchResult 搜索结果
     * @return 创建时间
     */
    private LocalDateTime parseCreatedAt(final ISearchService.SearchResult searchResult) {
        final String createdTime = searchResult.getCreatedTime();
        if (createdTime != null && !createdTime.isEmpty()) {
            try {
                return LocalDateTime.parse(createdTime);
            } catch (Exception e) {
                log.warn("无法解析创建时间: {}", createdTime, e);
                return null;
            }
        }
        return null;
    }

    private Map<String, Object> toChangeSearchItem(final ChangeRequest changeRequest, final String keyword) {
        final Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", changeRequest.getId());
        item.put("type", "change");
        item.put("title", changeRequest.getTitle());
        item.put("description", changeRequest.getDescription() == null ? "变更请求" : changeRequest.getDescription());
        item.put("url", "/changes/" + changeRequest.getId());
        item.put("createdAt", changeRequest.getCreateTime() == null ? Instant.now().toString() : changeRequest.getCreateTime().toString());

        final Map<String, Object> creator = new LinkedHashMap<>();
        creator.put("id", changeRequest.getRequesterId());
        creator.put("name", changeRequest.getRequesterId() == null ? "unknown" : "user-" + changeRequest.getRequesterId());
        item.put("creator", creator);

        final String title = changeRequest.getTitle() == null ? "" : changeRequest.getTitle();
        final String highlighted = keyword == null || keyword.isBlank() ? title : title.replace(keyword, "<mark>" + keyword + "</mark>");
        item.put("highlight", Map.of("title", highlighted));
        return item;
    }
    
    private PageResult<DocumentResponse> convertSearchResultToDocumentPage(final PageResult<ISearchService.SearchResult> searchResults, final Long userId) {
        final List<DocumentResponse> list = searchResults.getList().stream()
                .map(sr -> {
                    final Document doc = documentService.getById(sr.getId(), userId, false);
                    return doc != null ? DocumentResponse.fromEntity(doc) : null;
                })
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
        return PageResult.of(list, searchResults.getTotal(), searchResults.getPage(), searchResults.getPageSize());
    }
    
    private PageResult<ProjectDTO> convertSearchResultToProjectPage(final PageResult<ISearchService.SearchResult> searchResults) {
        final List<ProjectDTO> list = searchResults.getList().stream()
                .map(sr -> {
                    final Project p = projectService.getById(sr.getId());
                    return p != null ? projectDtoMapper.toDto(p) : null;
                })
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
        return PageResult.of(list, searchResults.getTotal(), searchResults.getPage(), searchResults.getPageSize());
    }
    
    private PageResult<TaskResponse> convertSearchResultToTaskPage(final PageResult<ISearchService.SearchResult> searchResults) {
        final List<TaskResponse> list = searchResults.getList().stream()
                .map(sr -> {
                    final Task t = taskService.getTaskById(sr.getId());
                    // Note: This conversion is simplified. In TaskController there's a more detailed conversion.
                    // For search results, we might want a simpler DTO or a proper mapper.
                    return t != null ? TaskResponse.builder()
                            .id(t.getId())
                            .title(t.getTitle())
                            .status(com.promanage.common.enums.TaskStatus.getByCode(t.getStatus()))
                            .priority(com.promanage.common.enums.Priority.getByCode(t.getPriority()))
                            .projectId(t.getProjectId())
                            .createTime(t.getCreateTime())
                            .build() : null;
                })
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
        return PageResult.of(list, searchResults.getTotal(), searchResults.getPage(), searchResults.getPageSize());
    }
}
