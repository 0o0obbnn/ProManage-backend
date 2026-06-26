package com.promanage.api.controller;

import com.promanage.common.result.PageResult;
import com.promanage.api.support.MyBatisMapperScanTestConfig;
import com.promanage.dto.ProjectDTO;
import com.promanage.infrastructure.security.SecurityConfig;
import com.promanage.infrastructure.security.JwtAuthenticationEntryPoint;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.service.IProjectService;
import com.promanage.service.mapper.ProjectDtoMapper;
import com.promanage.service.IDocumentService;
import com.promanage.service.IChangeRequestService;
import com.promanage.service.ISearchService;
import com.promanage.service.ITaskService;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.Task;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.mybatis.spring.mapper.MapperFactoryBean;
import com.promanage.service.mapper.AuditLogMapper;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        value = SearchController.class,
        excludeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = MapperFactoryBean.class),
        properties = "spring.main.lazy-initialization=true"
)
@Import({MyBatisMapperScanTestConfig.class, SecurityConfig.class})
@WithMockUser(authorities = "search:read")
class SearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ISearchService searchService;

    @MockitoBean
    private IProjectService projectService;

    @MockitoBean
    private ITaskService taskService;

    @MockitoBean
    private IDocumentService documentService;

    @MockitoBean
    private IChangeRequestService changeRequestService;

    @MockitoBean
    private ProjectDtoMapper projectDtoMapper;

    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @MockitoBean
    private JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    @MockitoBean
    private RedisTemplate<String, String> redisTemplate;

    @MockitoBean
    private AuditLogMapper auditLogMapper;

    @Test
    void globalSearch_withValidParameters_shouldReturnResults() throws Exception {
        // Given
        PageResult<ISearchService.SearchResult> searchResult = PageResult.of(
                Arrays.asList(
                        createTestSearchResult("document", 1L, "Test Document", "Test content"),
                        createTestSearchResult("project", 1L, "Test Project", "Test description")
                ), 
                2L, 1, 20
        );
        when(searchService.globalSearch(anyString(), anyString(), org.mockito.ArgumentMatchers.<String>isNull(), anyInt(), anyInt()))
                .thenReturn(searchResult);

        // When & Then
        mockMvc.perform(get("/api/v1/search")
                .param("q", "test")
                .param("type", "all")
                .param("page", "1")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("操作成功"))
                .andExpect(jsonPath("$.data.list").isArray())
                .andExpect(jsonPath("$.data.list.length()").value(2))
                .andExpect(jsonPath("$.data.total").value(2));
    }

    @Test
    void globalSearch_withProjectFilter_shouldReturnFilteredResults() throws Exception {
        // Given
        PageResult<ISearchService.SearchResult> searchResult = PageResult.of(
                Arrays.asList(
                        createTestSearchResult("document", 1L, "Test Document", "Test content")
                ), 
                1L, 1, 20
        );
        when(searchService.globalSearch(anyString(), anyString(), eq("1"), anyInt(), anyInt()))
                .thenReturn(searchResult);
        when(projectService.isProjectMember(eq(1L), anyLong())).thenReturn(true);

        // When & Then
        mockMvc.perform(get("/api/v1/search")
                .param("q", "test")
                .param("type", "document")
                .param("projectId", "1")
                .param("page", "1")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list.length()").value(1));
    }

    @Test
    void getSearchSuggestions_withValidKeyword_shouldReturnSuggestions() throws Exception {
        // Given
        List<com.promanage.service.dto.response.SearchSuggestionResponse> suggestions = Arrays.asList(
                new com.promanage.service.dto.response.SearchSuggestionResponse("Test Document", "document", 1.0d, null),
                new com.promanage.service.dto.response.SearchSuggestionResponse("Test Project", "project", 0.9d, null),
                new com.promanage.service.dto.response.SearchSuggestionResponse("Test Task", "task", 0.8d, null)
        );
        when(searchService.getSearchSuggestions(anyString(), any(), any(), anyInt())).thenReturn(suggestions);

        // When & Then
        mockMvc.perform(get("/api/v1/search/suggestions")
                .param("prefix", "test")
                .param("limit", "10")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(3));
    }

    @Test
    void searchDocuments_withValidKeyword_shouldReturnDocuments() throws Exception {
        // Given
        PageResult<ISearchService.SearchResult> documentResult = PageResult.of(
                Arrays.asList(createTestSearchResult("document", 1L, "Test Document", "Test content")),
                1L, 1, 20
        );
        when(searchService.searchDocuments(anyString(), any(), anyInt(), anyInt()))
                .thenReturn(documentResult);
        when(documentService.getById(eq(1L), anyLong(), eq(false))).thenReturn(createTestDocument());

        // When & Then
        mockMvc.perform(get("/api/v1/search/documents")
                .param("q", "test")
                .param("page", "1")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list").isArray())
                .andExpect(jsonPath("$.data.list.length()").value(1));
    }

    @Test
    void searchDocuments_withProjectFilter_shouldReturnFilteredDocuments() throws Exception {
        // Given
        PageResult<ISearchService.SearchResult> documentResult = PageResult.of(
                Arrays.asList(createTestSearchResult("document", 1L, "Test Document", "Test content")),
                1L, 1, 20
        );
        when(searchService.searchDocuments(anyString(), eq(1L), anyInt(), anyInt()))
                .thenReturn(documentResult);
        when(projectService.isProjectMember(eq(1L), anyLong())).thenReturn(true);
        when(documentService.getById(eq(1L), anyLong(), eq(false))).thenReturn(createTestDocument());

        // When & Then
        mockMvc.perform(get("/api/v1/search/documents")
                .param("q", "test")
                .param("projectId", "1")
                .param("page", "1")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list.length()").value(1));
    }

    @Test
    void searchProjects_withValidKeyword_shouldReturnProjects() throws Exception {
        // Given
        PageResult<ISearchService.SearchResult> projectResult = PageResult.of(
                Arrays.asList(createTestSearchResult("project", 1L, "Test Project", "Test description")),
                1L, 1, 20
        );
        when(searchService.searchProjects(anyString(), anyInt(), anyInt()))
                .thenReturn(projectResult);
        Project project = createTestProject();
        when(projectService.getById(eq(1L))).thenReturn(project);
        when(projectDtoMapper.toDto(project)).thenReturn(createTestProjectDto());

        // When & Then
        mockMvc.perform(get("/api/v1/search/projects")
                .param("q", "test")
                .param("page", "1")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list").isArray())
                .andExpect(jsonPath("$.data.list.length()").value(1));
    }

    @Test
    void searchTasks_withValidKeyword_shouldReturnTasks() throws Exception {
        // Given
        PageResult<ISearchService.SearchResult> taskResult = PageResult.of(
                Arrays.asList(createTestSearchResult("task", 1L, "Test Task", "Test task description")),
                1L, 1, 20
        );
        when(searchService.searchTasks(anyString(), any(), anyInt(), anyInt()))
                .thenReturn(taskResult);
        when(taskService.getTaskById(eq(1L))).thenReturn(createTestTask());

        // When & Then
        mockMvc.perform(get("/api/v1/search/tasks")
                .param("q", "test")
                .param("page", "1")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list").isArray())
                .andExpect(jsonPath("$.data.list.length()").value(1));
    }

    @Test
    void searchTasks_withProjectFilter_shouldReturnFilteredTasks() throws Exception {
        // Given
        PageResult<ISearchService.SearchResult> taskResult = PageResult.of(
                Arrays.asList(createTestSearchResult("task", 1L, "Test Task", "Test task description")),
                1L, 1, 20
        );
        when(searchService.searchTasks(anyString(), eq(1L), anyInt(), anyInt()))
                .thenReturn(taskResult);
        when(projectService.isProjectMember(eq(1L), anyLong())).thenReturn(true);
        when(taskService.getTaskById(eq(1L))).thenReturn(createTestTask());

        // When & Then
        mockMvc.perform(get("/api/v1/search/tasks")
                .param("q", "test")
                .param("projectId", "1")
                .param("page", "1")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list.length()").value(1));
    }

    @Test
    void globalSearch_withEmptyResults_shouldReturnEmptyList() throws Exception {
        // Given
        PageResult<ISearchService.SearchResult> searchResult = PageResult.of(
                Collections.emptyList(), 0L, 1, 20
        );
        when(searchService.globalSearch(anyString(), anyString(), org.mockito.ArgumentMatchers.<String>isNull(), anyInt(), anyInt()))
                .thenReturn(searchResult);

        // When & Then
        mockMvc.perform(get("/api/v1/search")
                .param("q", "nonexistent")
                .param("type", "all")
                .param("page", "1")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list").isArray())
                .andExpect(jsonPath("$.data.list.length()").value(0))
                .andExpect(jsonPath("$.data.total").value(0));
    }

    // Helper methods to create test entities
    private ISearchService.SearchResult createTestSearchResult(String type, Long id, String title, String content) {
        return new ISearchService.SearchResult(
                type, id, title, content, content, 
                "testuser", "2025-10-07T10:00:00", "2025-10-07T10:00:00", 1L, "Test Project"
        );
    }

    private Document createTestDocument() {
        Document document = new Document();
        document.setId(1L);
        document.setTitle("Test Document");
        document.setSummary("Test content");
        document.setType("PRD");
        document.setStatus(2);
        document.setProjectId(1L);
        document.setFolderId(0L);
        document.setCurrentVersion("1.0.0");
        document.setIsTemplate(false);
        return document;
    }

    private Project createTestProject() {
        Project project = new Project();
        project.setId(1L);
        project.setName("Test Project");
        project.setCode("TEST");
        project.setDescription("Test description");
        project.setStatus(1);
        project.setOrganizationId(1L);
        project.setOwnerId(1L);
        project.setPriority(2);
        project.setProgress(10);
        return project;
    }

    private ProjectDTO createTestProjectDto() {
        return ProjectDTO.builder()
                .id(1L)
                .name("Test Project")
                .code("TEST")
                .description("Test description")
                .organizationId(1L)
                .ownerId(1L)
                .progress(10)
                .build();
    }

    private Task createTestTask() {
        Task task = new Task();
        task.setId(1L);
        task.setTitle("Test Task");
        task.setDescription("Test task description");
        task.setStatus(0);
        task.setPriority(2);
        task.setProjectId(1L);
        return task;
    }

    
}
