package com.promanage.api.controller;

import com.promanage.common.result.PageResult;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.service.IProjectService;
import com.promanage.service.mapper.ProjectDtoMapper;
import com.promanage.service.service.IDocumentService;
import com.promanage.service.service.ISearchService;
import com.promanage.service.service.ITaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SearchControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private ISearchService searchService;

    @Mock
    private IProjectService projectService;

    @Mock
    private ITaskService taskService;

    @Mock
    private IDocumentService documentService;

    @Mock
    private ProjectDtoMapper projectDtoMapper;

    @InjectMocks
    private SearchController searchController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(searchController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnStructuredSuggestions_withTextTypeAndScore() throws Exception {
        when(searchService.getSearchSuggestions(
                org.mockito.ArgumentMatchers.eq("al"),
                org.mockito.ArgumentMatchers.nullable(String.class),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq(10)))
                .thenReturn(List.of(
                        new com.promanage.service.dto.response.SearchSuggestionResponse("alpha", "document", 1.0d, null),
                        new com.promanage.service.dto.response.SearchSuggestionResponse("beta", "task", 0.8d, null)
                ));

        mockMvc.perform(get("/api/v1/search/suggestions")
                        .param("prefix", "al"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].text").value("alpha"))
                .andExpect(jsonPath("$.data[0].type").value("document"))
                .andExpect(jsonPath("$.data[0].score").value(1.0));
    }

    @Test
    void shouldFilterByTypes_whenTypesParamProvided() throws Exception {
        when(searchService.getSearchSuggestions(anyString(), org.mockito.ArgumentMatchers.eq("task"), org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.eq(10)))
                .thenReturn(List.of(
                        new com.promanage.service.dto.response.SearchSuggestionResponse("beta", "task", 0.8d, null)
                ));

        mockMvc.perform(get("/api/v1/search/suggestions")
                        .param("prefix", "be")
                        .param("types", "task"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].type").value("task"));
    }
}
