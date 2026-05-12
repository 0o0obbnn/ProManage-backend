package com.promanage.api.controller;

import com.promanage.api.dto.request.UpdateProjectMemberRoleRequest;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IProjectService;
import com.promanage.service.dto.ProjectMemberDTO;
import com.promanage.infrastructure.security.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProjectControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private IProjectService projectService;

    @InjectMocks
    private ProjectController projectController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(projectController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldUpdateMemberRole_whenValidRequest() throws Exception {
        ProjectMemberDTO member = ProjectMemberDTO.builder()
                .projectId(10L)
                .userId(20L)
                .roleId(3L)
                .roleName("Developer")
                .roleCode("PROJECT_DEV")
                .build();

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));
            when(projectService.updateProjectMemberRole(eq(10L), eq(20L), eq(3L), eq(99L))).thenReturn(member);

            mockMvc.perform(put("/api/v1/projects/10/members/20")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "roleId": 3
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.userId").value(20))
                    .andExpect(jsonPath("$.data.roleId").value(3));
        }
    }

    @Test
    void shouldReturn404_whenMemberNotFound() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));
            when(projectService.updateProjectMemberRole(eq(10L), eq(20L), eq(3L), eq(99L)))
                    .thenThrow(new BusinessException(ResultCode.NOT_FOUND, "项目成员不存在"));

            mockMvc.perform(put("/api/v1/projects/10/members/20")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "roleId": 3
                                    }
                                    """))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(404));
        }
    }

    @Test
    void shouldReturn403_whenNoPermission() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));
            when(projectService.updateProjectMemberRole(eq(10L), eq(20L), eq(3L), eq(99L)))
                    .thenThrow(new BusinessException(ResultCode.FORBIDDEN, "无权操作该项目"));

            mockMvc.perform(put("/api/v1/projects/10/members/20")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "roleId": 3
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(403));
        }
    }
}
