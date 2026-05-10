package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.common.result.ResultCode;
import com.promanage.dto.CreateProjectRequestDTO;
import com.promanage.dto.UpdateProjectRequestDTO;
import com.promanage.service.dto.ProjectMemberDTO;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectMember;
import com.promanage.service.entity.Role;
import com.promanage.service.IProjectActivityService;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.ProjectMemberMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.service.IPermissionService;
import com.promanage.service.service.IRoleService;
import com.promanage.service.service.IUserService;
import com.promanage.infrastructure.security.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProjectServiceImpl 补充测试 - 边界条件和异常场景")
class ProjectServiceImplAdditionalTest {

    @Mock
    private ProjectMapper projectMapper;
    @Mock
    private ProjectMemberMapper projectMemberMapper;
    @Mock
    private IUserService userService;
    @Mock
    private IRoleService roleService;
    @Mock
    private IPermissionService permissionService;
    @Mock
    private TaskMapper taskMapper;
    @Mock
    private DocumentMapper documentMapper;
    @Mock
    private ChangeRequestMapper changeRequestMapper;
    @Mock
    private IProjectActivityService projectActivityService;

    private ProjectServiceImpl projectService;
    private MockedStatic<SecurityUtils> securityUtilsMock;

    @BeforeEach
    void setUp() {
        projectService = new ProjectServiceImpl(
            projectMapper, projectMemberMapper, userService, roleService, 
            permissionService, taskMapper, documentMapper, changeRequestMapper, projectActivityService
        );
        securityUtilsMock = mockStatic(SecurityUtils.class);
    }

    @Test
    @DisplayName("创建项目 - 项目名称已存在")
    void createProject_ProjectNameExists_ThrowException() {
        securityUtilsMock.when(SecurityUtils::getCurrentUserId)
            .thenReturn(Optional.of(1L));

        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setName("Existing Project");
        request.setOrganizationId(1L);
        request.setCreatorId(1L);

        when(projectMapper.selectOne(any(LambdaQueryWrapper.class)))
            .thenReturn(new Project());

        assertThatThrownBy(() -> projectService.createProject(request))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("项目名称已存在");

        verify(projectMapper, never()).insert(any(Project.class));
    }

    @Test
    @DisplayName("创建项目 - 组织不存在")
    void createProject_OrganizationNotFound_ThrowException() {
        securityUtilsMock.when(SecurityUtils::getCurrentUserId)
            .thenReturn(Optional.of(1L));

        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setName("New Project");
        request.setOrganizationId(999L);
        request.setCreatorId(1L);

        when(projectMapper.selectOne(any(LambdaQueryWrapper.class)))
            .thenReturn(null);

        assertThatThrownBy(() -> projectService.createProject(request))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("组织不存在");
    }

    @Test
    @DisplayName("创建项目 - 参数为空")
    void createProject_NullRequest_ThrowException() {
        assertThatThrownBy(() -> projectService.createProject(null))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("项目信息不能为空");
    }

    @Test
    @DisplayName("创建项目 - 项目名称为空字符串")
    void createProject_EmptyProjectName_ThrowException() {
        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setName("");
        request.setOrganizationId(1L);
        request.setCreatorId(1L);

        assertThatThrownBy(() -> projectService.createProject(request))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("项目名称不能为空");
    }

    @Test
    @DisplayName("创建项目 - 未登录用户")
    void createProject_UnauthorizedUser_ThrowException() {
        securityUtilsMock.when(SecurityUtils::getCurrentUserId)
            .thenReturn(Optional.empty());

        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setName("New Project");
        request.setOrganizationId(1L);

        assertThatThrownBy(() -> projectService.createProject(request))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("未登录");
    }

    @Test
    @DisplayName("更新项目 - 项目不存在")
    void updateProject_ProjectNotFound_ThrowException() {
        securityUtilsMock.when(SecurityUtils::getCurrentUserId)
            .thenReturn(Optional.of(1L));

        UpdateProjectRequestDTO request = new UpdateProjectRequestDTO();
        request.setId(999L);
        request.setName("Updated Project");

        when(projectMapper.selectById(999L))
            .thenReturn(null);

        assertThatThrownBy(() -> projectService.updateProject(request))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("项目不存在");
    }

    @Test
    @DisplayName("更新项目 - 无权限")
    void updateProject_NoPermission_ThrowException() {
        securityUtilsMock.when(SecurityUtils::getCurrentUserId)
            .thenReturn(Optional.of(2L));

        UpdateProjectRequestDTO request = new UpdateProjectRequestDTO();
        request.setId(1L);
        request.setName("Updated Project");

        Project existingProject = new Project();
        existingProject.setId(1L);
        existingProject.setName("Original Project");

        when(projectMapper.selectById(1L))
            .thenReturn(existingProject);

        when(permissionService.canAccessProject(2L, 1L))
            .thenReturn(false);

        assertThatThrownBy(() -> projectService.updateProject(request))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("您无权修改此项目");
    }

    @Test
    @DisplayName("更新项目 - 参数为空")
    void updateProject_NullRequest_ThrowException() {
        assertThatThrownBy(() -> projectService.updateProject(null))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("项目信息不能为空");
    }

    @Test
    @DisplayName("删除项目 - 项目不存在")
    void deleteProject_ProjectNotFound_ThrowException() {
        Long projectId = 999L;
        Long userId = 1L;

        when(projectMapper.selectById(projectId))
            .thenReturn(null);

        assertThatThrownBy(() -> projectService.deleteProject(projectId, userId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("项目不存在");
    }

    @Test
    @DisplayName("删除项目 - 非管理员")
    void deleteProject_NonAdmin_ThrowException() {
        Long projectId = 1L;
        Long userId = 2L;

        Project project = new Project();
        project.setId(projectId);
        project.setName("Test Project");

        when(projectMapper.selectById(projectId))
            .thenReturn(project);

        when(permissionService.isProjectAdmin(userId, projectId))
            .thenReturn(false);

        assertThatThrownBy(() -> projectService.deleteProject(projectId, userId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("只有项目管理员才能删除项目");
    }

    @Test
    @DisplayName("添加项目成员 - 成员已存在")
    void addProjectMember_MemberAlreadyExists_ThrowException() {
        Long projectId = 1L;
        Long userId = 2L;

        ProjectMember existingMember = new ProjectMember();
        existingMember.setProjectId(projectId);
        existingMember.setUserId(userId);

        when(projectMemberMapper.selectOne(any(LambdaQueryWrapper.class)))
            .thenReturn(existingMember);

        assertThatThrownBy(() -> projectService.addProjectMember(projectId, userId, "MEMBER"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("该用户已是项目成员");
    }

    @Test
    @DisplayName("添加项目成员 - 用户不存在")
    void addProjectMember_UserNotFound_ThrowException() {
        Long projectId = 1L;
        Long userId = 999L;

        when(projectMemberMapper.selectOne(any(LambdaQueryWrapper.class)))
            .thenReturn(null);

        when(userService.getById(userId))
            .thenReturn(null);

        assertThatThrownBy(() -> projectService.addProjectMember(projectId, userId, "MEMBER"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("用户不存在");
    }

    @Test
    @DisplayName("移除项目成员 - 成员不存在")
    void removeProjectMember_MemberNotFound_ThrowException() {
        Long projectId = 1L;
        Long userId = 999L;

        when(projectMemberMapper.selectOne(any(LambdaQueryWrapper.class)))
            .thenReturn(null);

        assertThatThrownBy(() -> projectService.removeProjectMember(projectId, userId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("该用户不是项目成员");
    }

    @Test
    @DisplayName("移除项目成员 - 最后一个管理员不能移除")
    void removeProjectMember_LastAdminCannotRemove_ThrowException() {
        Long projectId = 1L;
        Long userId = 1L;

        ProjectMember member = new ProjectMember();
        member.setProjectId(projectId);
        member.setUserId(userId);
        member.setRole("ADMIN");

        when(projectMemberMapper.selectOne(any(LambdaQueryWrapper.class)))
            .thenReturn(member);

        when(projectMemberMapper.selectCount(any(LambdaQueryWrapper.class)))
            .thenReturn(1L);

        assertThatThrownBy(() -> projectService.removeProjectMember(projectId, userId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("不能移除最后一个管理员");
    }

    @Test
    @DisplayName("查询项目列表 - 空结果")
    void listProjects_EmptyResult() {
        Page<Project> page = new Page<>(1, 10);
        page.setRecords(Collections.emptyList());

        when(projectMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
            .thenReturn(page);

        PageResult<Project> result = projectService.listProjects(1, 10, null, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getRecords()).isEmpty();
        assertThat(result.getTotal()).isEqualTo(0);
    }

    @Test
    @DisplayName("查询项目列表 - 大页码")
    void listProjects_LargePageNumber() {
        Page<Project> page = new Page<>(100, 10);
        page.setRecords(Collections.emptyList());

        when(projectMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
            .thenReturn(page);

        PageResult<Project> result = projectService.listProjects(100, 10, null, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getRecords()).isEmpty();
    }

    @Test
    @DisplayName("查询项目详情 - 项目已删除")
    void getProjectById_DeletedProject_ThrowException() {
        Long projectId = 1L;

        Project project = new Project();
        project.setId(projectId);
        project.setName("Test Project");
        project.setDeleted(true);

        when(projectMapper.selectById(projectId))
            .thenReturn(project);

        assertThatThrownBy(() -> projectService.getProjectById(projectId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("项目不存在");
    }

    @Test
    @DisplayName("批量删除项目 - 空列表")
    void batchDeleteProjects_EmptyList() {
        List<Long> ids = Collections.emptyList();

        int result = projectService.batchDeleteProjects(ids);

        assertThat(result).isEqualTo(0);
        verify(projectMapper, never()).delete(any(LambdaQueryWrapper.class));
    }

    @Test
    @DisplayName("批量删除项目 - 部分失败")
    void batchDeleteProjects_PartialFailure() {
        List<Long> ids = List.of(1L, 2L, 999L);

        Project project1 = new Project();
        project1.setId(1L);
        project1.setDeleted(false);

        Project project2 = new Project();
        project2.setId(2L);
        project2.setDeleted(false);

        when(projectMapper.selectById(1L))
            .thenReturn(project1);
        when(projectMapper.selectById(2L))
            .thenReturn(project2);
        when(projectMapper.selectById(999L))
            .thenReturn(null);

        when(projectMapper.deleteById(1L))
            .thenReturn(1);
        when(projectMapper.deleteById(2L))
            .thenReturn(1);

        int result = projectService.batchDeleteProjects(ids);

        assertThat(result).isEqualTo(2);
        verify(projectMapper, times(2)).deleteById(anyLong());
    }

    @Test
    @DisplayName("获取项目统计 - 空项目")
    void getProjectStatistics_EmptyProject() {
        Long projectId = 1L;

        when(taskMapper.selectCount(any(LambdaQueryWrapper.class)))
            .thenReturn(0L);
        when(documentMapper.selectCount(any(LambdaQueryWrapper.class)))
            .thenReturn(0L);
        when(changeRequestMapper.selectCount(any(LambdaQueryWrapper.class)))
            .thenReturn(0L);
        when(projectMemberMapper.selectCount(any(LambdaQueryWrapper.class)))
            .thenReturn(0L);

        var statistics = projectService.getProjectStatistics(projectId);

        assertThat(statistics).isNotNull();
        assertThat(statistics.getTaskCount()).isEqualTo(0);
        assertThat(statistics.getDocumentCount()).isEqualTo(0);
        assertThat(statistics.getChangeRequestCount()).isEqualTo(0);
        assertThat(statistics.getMemberCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("获取项目统计 - 项目不存在")
    void getProjectStatistics_ProjectNotFound_ThrowException() {
        Long projectId = 999L;

        when(projectMapper.selectById(projectId))
            .thenReturn(null);

        assertThatThrownBy(() -> projectService.getProjectStatistics(projectId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("项目不存在");
    }

    @Test
    @DisplayName("更新项目状态 - 无效状态")
    void updateProjectStatus_InvalidStatus_ThrowException() {
        Long projectId = 1L;
        String invalidStatus = "INVALID_STATUS";

        Project project = new Project();
        project.setId(projectId);
        project.setName("Test Project");
        project.setStatus("ACTIVE");

        when(projectMapper.selectById(projectId))
            .thenReturn(project);

        assertThatThrownBy(() -> projectService.updateProjectStatus(projectId, invalidStatus))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("无效的项目状态");
    }

    @Test
    @DisplayName("搜索项目 - 特殊字符")
    void searchProjects_SpecialCharacters() {
        Page<Project> page = new Page<>(1, 10);
        page.setRecords(Collections.emptyList());

        when(projectMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
            .thenReturn(page);

        PageResult<Project> result = projectService.searchProjects("Test!@#$%", 1, 10, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getRecords()).isEmpty();
    }

    @AfterEach
    void tearDown() {
        securityUtilsMock.close();
    }
}
