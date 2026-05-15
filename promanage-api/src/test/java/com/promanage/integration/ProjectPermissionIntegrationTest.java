package com.promanage.integration;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.api.controller.ProjectController;
import com.promanage.dto.ProjectDTO;
import com.promanage.service.IProjectService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@EnabledIfSystemProperty(named = "run.integration.tests", matches = "true")
class ProjectPermissionIntegrationTest {

    private MockMvc mockMvc;

    @Mock
    private IProjectService projectService;

    @InjectMocks
    private ProjectController projectController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(projectController)
                .setControllerAdvice(new AuthenticationExceptionAdvice(), new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void whenHasProjectReadAuthority_thenCanGetProject() throws Exception {
        ProjectDTO projectDTO = ProjectDTO.builder()
                .id(100L)
                .name("Demo Project")
                .build();
        when(projectService.getProjectDTOById(eq(100L), eq(1L))).thenReturn(projectDTO);

        mockMvc.perform(get("/api/v1/projects/100")
                        .with(authenticatedUser(1L, "project:read")))
                .andExpect(status().isOk());
    }

    @Test
    void whenMissingAuthentication_thenUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/projects/100"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void whenHasProjectDeleteAuthority_thenCanDeleteProject() throws Exception {
        doNothing().when(projectService).deleteProject(eq(100L), eq(1L));

        mockMvc.perform(delete("/api/v1/projects/100")
                        .with(authenticatedUser(1L, "project:delete")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void whenServiceRejectsAccess_thenForbidden() throws Exception {
        when(projectService.getProjectDTOById(eq(100L), eq(1L)))
                .thenThrow(new BusinessException(ResultCode.FORBIDDEN, "无权访问项目"));

        mockMvc.perform(get("/api/v1/projects/100")
                        .with(authenticatedUser(1L, "project:read")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @RestControllerAdvice
    static class AuthenticationExceptionAdvice {
        @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
        @ResponseStatus(HttpStatus.UNAUTHORIZED)
        public Result<Void> handleAuthenticationCredentialsNotFound(AuthenticationCredentialsNotFoundException exception) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), exception.getMessage());
        }
    }

    private RequestPostProcessor authenticatedUser(Long userId, String... authorities) {
        return request -> {
            List<GrantedAuthority> grantedAuthorities = new java.util.ArrayList<>();
            for (String authority : authorities) {
                grantedAuthorities.add(new SimpleGrantedAuthority(authority));
            }
            UsernamePasswordAuthenticationToken authenticationToken =
                    new UsernamePasswordAuthenticationToken("mockUser", "password", grantedAuthorities);
            Map<String, Object> details = new HashMap<>();
            details.put("userId", userId);
            authenticationToken.setDetails(details);
            SecurityContextHolder.getContext().setAuthentication(authenticationToken);
            request.setUserPrincipal(authenticationToken);
            return request;
        };
    }
}
