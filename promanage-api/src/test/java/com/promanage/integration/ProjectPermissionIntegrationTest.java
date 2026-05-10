package com.promanage.integration;

import com.promanage.api.controller.ProjectController;
import com.promanage.service.IProjectService;
import com.promanage.service.service.IPermissionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProjectController.class)
class ProjectPermissionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean(name = "permissionService")
    private IPermissionService permissionService;

    @MockitoBean
    private IProjectService projectService;

    @MockitoBean
    private com.promanage.service.service.IUserService userService;

    @MockitoBean
    private com.promanage.service.mapper.ProjectDtoMapper projectDtoMapper;

    @Test
    @WithMockUser(username = "user", roles = "USER")
    void whenMember_thenCanGetProject() throws Exception {
        // Mock permission check: user has ID 1, projectId 100
        // In WithMockUser, we don't have a numeric ID easily, 
        // but our CustomUserDetails has it. 
        // For @PreAuthorize("@permissionService.isProjectMember(authentication.principal.id, #projectId)")
        // we need to mock the principal or the service.
        
        when(permissionService.isProjectMember(anyLong(), eq(100L))).thenReturn(true);

        mockMvc.perform(get("/api/v1/projects/100"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "user", roles = "USER")
    void whenNotMember_thenForbidden() throws Exception {
        when(permissionService.isProjectMember(anyLong(), eq(100L))).thenReturn(false);

        mockMvc.perform(get("/api/v1/projects/100"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void whenAdmin_thenCanGetProjectEvenIfNotMember() throws Exception {
        // Even if not a member, hasRole('ADMIN') should allow access
        when(permissionService.isProjectMember(anyLong(), eq(100L))).thenReturn(false);

        mockMvc.perform(get("/api/v1/projects/100"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "user", roles = "USER")
    void whenNotAdmin_thenCannotDeleteProject() throws Exception {
        when(permissionService.isProjectAdmin(anyLong(), eq(100L))).thenReturn(false);

        mockMvc.perform(delete("/api/v1/projects/100").with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "project_admin", roles = "USER")
    void whenProjectAdmin_thenCanDeleteProject() throws Exception {
        when(permissionService.isProjectAdmin(anyLong(), eq(100L))).thenReturn(true);

        mockMvc.perform(delete("/api/v1/projects/100").with(csrf()))
                .andExpect(status().isOk());
    }
}
