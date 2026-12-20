package com.promanage.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.dto.CreateProjectRequestDTO;
import com.promanage.service.dto.ProjectMemberDTO;
import com.promanage.service.IProjectActivityService;
import com.promanage.service.mapper.ProjectDtoMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.ProjectMemberMapper;
import com.promanage.service.mapper.RoleMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.IPermissionService;
import com.promanage.service.IRoleService;
import com.promanage.service.IUserService;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectMember;
import com.promanage.service.entity.Role;
import com.promanage.service.entity.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceImplTest {

    @Mock
    private ProjectMapper projectMapper;
    @Mock
    private ProjectMemberMapper projectMemberMapper;
    @Mock
    private RoleMapper roleMapper;
    @Mock
    private IUserService userService;
    @Mock
    private IRoleService roleService;
    @Mock
    private IPermissionService permissionService;
    @Mock
    private ProjectDtoMapper projectDtoMapper;
    @Mock
    private TaskMapper taskMapper;
    @Mock
    private DocumentMapper documentMapper;
    @Mock
    private ChangeRequestMapper changeRequestMapper;
    @Mock
    private IProjectActivityService projectActivityService;

    @InjectMocks
    private ProjectServiceImpl projectService;

    @BeforeEach
    void setUpSecurityContext() {
        when(permissionService.isSuperAdmin(any())).thenReturn(false);
        // SecurityUtils is static; we rely on service method parameters instead of static context in tests.
    }

    @Test
    void shouldCreateProjectAndAssignOwnerWhenNonSuperAdmin() {
        Long creatorId = 10L;
        CreateProjectRequestDTO request = CreateProjectRequestDTO.builder()
                .name("Backend Refactor")
                .code("PROMANAGE_BACKEND")
                .description("Refactor backend module")
                .startDate(LocalDate.of(2025, 10, 1))
                .endDate(LocalDate.of(2025, 12, 1))
                .priority(2)
                .type("SOFTWARE")
                .build();

        User currentUser = new User();
        currentUser.setId(creatorId);
        currentUser.setOrganizationId(2L);
        currentUser.setRealName("Alice");

        Project newProject = new Project();
        newProject.setOwnerId(creatorId);

        given(userService.getById(creatorId)).willReturn(currentUser);
        given(projectDtoMapper.toEntity(request)).willReturn(newProject);
        given(projectMemberMapper.selectCount(any())).willReturn(0L);
        doAnswer(invocation -> {
            Project arg = invocation.getArgument(0);
            arg.setId(99L);
            return 1;
        }).when(projectMapper).insert((Project) any());

        projectService.createProject(request, creatorId);

        ArgumentCaptor<Project> projectCaptor = ArgumentCaptor.forClass(Project.class);
        verify(projectMapper).insert(projectCaptor.capture());
        Project saved = projectCaptor.getValue();
        assertThat(saved.getOrganizationId()).isEqualTo(2L);
        assertThat(saved.getStatus()).isEqualTo(1);
        assertThat(saved.getCreateTime()).isNotNull();

        ArgumentCaptor<ProjectMember> memberCaptor = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberMapper).insert(memberCaptor.capture());
        ProjectMember ownerMember = memberCaptor.getValue();
        assertThat(ownerMember.getUserId()).isEqualTo(creatorId);
        assertThat(ownerMember.getProjectId()).isEqualTo(saved.getId());
        assertThat(ownerMember.getRoleId()).isEqualTo(1L);
        assertThat(ownerMember.getStatus()).isEqualTo(1);
    }

    @Test
    void shouldRejectAddingMemberFromDifferentOrganization() {
        Long projectId = 20L;
        Long operatorId = 5L;
        Long targetUserId = 8L;

        Project project = new Project();
        project.setId(projectId);
        project.setOrganizationId(3L);
        project.setOwnerId(operatorId);

        User anotherUser = new User();
        anotherUser.setId(targetUserId);
        anotherUser.setOrganizationId(6L);

        given(permissionService.isProjectAdmin(operatorId, projectId)).willReturn(true);
        given(projectMapper.selectById(projectId)).willReturn(project);
        given(userService.getById(targetUserId)).willReturn(anotherUser);

        assertThatThrownBy(() -> projectService.addProjectMember(projectId, targetUserId, 2L, operatorId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("用户不属于该项目所在组织");

        verify(projectMemberMapper, never()).insert((ProjectMember) any());
    }

    @Test
    void shouldListProjectMembersWithUserAndRoleInfo() {
        Long projectId = 100L;
        Long requesterId = 30L;

        given(permissionService.isProjectMember(requesterId, projectId)).willReturn(true);
        Project project = new Project();
        project.setId(projectId);
        project.setOrganizationId(1L);
        given(projectMapper.selectById(projectId)).willReturn(project);
        ProjectMember member = new ProjectMember();
        member.setId(1L);
        member.setProjectId(projectId);
        member.setUserId(55L);
        member.setRoleId(7L);
        member.setJoinTime(LocalDateTime.now());
        member.setStatus(1);

        Page<ProjectMember> page = new Page<>(1, 20);
        page.setRecords(Collections.singletonList(member));
        page.setTotal(1);

        given(projectMemberMapper.selectPage(any(Page.class), any())).willReturn(page);

        User user = new User();
        user.setId(55L);
        user.setUsername("jdoe");
        user.setRealName("John Doe");
        user.setEmail("john@example.com");
        Map<Long, User> userMap = new HashMap<>();
        userMap.put(55L, user);
        given(userService.getByIds(any())).willReturn(userMap);

        Role role = new Role();
        role.setId(7L);
        role.setRoleName("Developer");
        role.setRoleCode("PROJECT_DEV");
        given(roleMapper.selectBatchIds(any())).willReturn(Collections.singletonList(role));

        PageResult<ProjectMemberDTO> result = projectService.listProjectMembers(projectId, requesterId, 1, 20, null);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getList()).hasSize(1);
        ProjectMemberDTO dto = result.getList().get(0);
        assertThat(dto.getUserId()).isEqualTo(55L);
        assertThat(dto.getRoleCode()).isEqualTo("PROJECT_DEV");
        assertThat(dto.getUsername()).isEqualTo("jdoe");
    }

    @Test
    void shouldUpdateMemberRole_whenValidRequest() {
        Long projectId = 100L;
        Long targetUserId = 55L;
        Long roleId = 9L;
        Long operatorId = 30L;

        Project project = new Project();
        project.setId(projectId);
        project.setOrganizationId(1L);

        ProjectMember member = new ProjectMember();
        member.setId(1L);
        member.setProjectId(projectId);
        member.setUserId(targetUserId);
        member.setRoleId(7L);
        member.setStatus(1);
        member.setDeleted(false);

        User user = new User();
        user.setId(targetUserId);
        user.setUsername("jdoe");
        user.setRealName("John Doe");
        user.setEmail("john@example.com");

        Role role = new Role();
        role.setId(roleId);
        role.setRoleName("Tester");
        role.setRoleCode("PROJECT_TESTER");

        given(permissionService.isSuperAdmin(operatorId)).willReturn(false);
        given(permissionService.isProjectAdmin(operatorId, projectId)).willReturn(true);
        given(projectMapper.selectById(projectId)).willReturn(project);
        given(roleService.getById(roleId)).willReturn(role);
        given(projectMemberMapper.selectOne(any())).willReturn(member);
        // toMemberDto 单条查询走批量接口（updateProjectMemberRole 已将 member.roleId 更新为 roleId=9L）
        Map<Long, User> userMap = new HashMap<>();
        userMap.put(targetUserId, user);
        given(userService.getByIds(any())).willReturn(userMap);
        Role memberRole = new Role();
        memberRole.setId(roleId);
        memberRole.setRoleName("Tester");
        memberRole.setRoleCode("PROJECT_TESTER");
        given(roleMapper.selectBatchIds(any())).willReturn(Collections.singletonList(memberRole));

        ProjectMemberDTO result = projectService.updateProjectMemberRole(projectId, targetUserId, roleId, operatorId);

        assertThat(result.getUserId()).isEqualTo(targetUserId);
        assertThat(result.getRoleId()).isEqualTo(roleId);
        assertThat(result.getRoleCode()).isEqualTo("PROJECT_TESTER");
        verify(projectMemberMapper).updateById(member);
        verify(projectActivityService).recordActivity(projectId, operatorId, "MEMBER_ROLE_UPDATED", "更新项目成员角色");
    }

    @Test
    void shouldReturn404_whenMemberNotFound() {
        Long projectId = 100L;
        Long targetUserId = 55L;
        Long roleId = 9L;
        Long operatorId = 30L;

        Project project = new Project();
        project.setId(projectId);
        project.setOrganizationId(1L);

        given(permissionService.isSuperAdmin(operatorId)).willReturn(false);
        given(permissionService.isProjectAdmin(operatorId, projectId)).willReturn(true);
        given(projectMapper.selectById(projectId)).willReturn(project);
        given(roleService.getById(roleId)).willReturn(new Role());
        given(projectMemberMapper.selectOne(any())).willReturn(null);

        assertThatThrownBy(() -> projectService.updateProjectMemberRole(projectId, targetUserId, roleId, operatorId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(404);
    }

    @Test
    void shouldReturn403_whenNoPermission() {
        Long projectId = 100L;
        Long targetUserId = 55L;
        Long roleId = 9L;
        Long operatorId = 30L;

        Project project = new Project();
        project.setId(projectId);
        project.setOrganizationId(1L);

        given(permissionService.isSuperAdmin(operatorId)).willReturn(false);
        given(permissionService.isProjectAdmin(operatorId, projectId)).willReturn(false);
        given(permissionService.isOrganizationAdmin(operatorId, 1L)).willReturn(false);
        given(projectMapper.selectById(projectId)).willReturn(project);

        assertThatThrownBy(() -> projectService.updateProjectMemberRole(projectId, targetUserId, roleId, operatorId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权操作该项目");
    }

    @Test
    void shouldLockTasksOnArchive() {
        Long projectId = 100L;
        Long operatorId = 30L;

        // 超级管理员绕过权限校验
        given(permissionService.isSuperAdmin(operatorId)).willReturn(true);

        Project project = new Project();
        project.setId(projectId);
        project.setOrganizationId(1L);
        project.setOwnerId(operatorId);
        project.setStatus(1);
        given(projectMapper.selectById(projectId)).willReturn(project);
        given(taskMapper.update(any(), any())).willReturn(0);

        projectService.archive(projectId, operatorId);

        // 验证项目被归档（status=3）
        ArgumentCaptor<Project> projectCaptor = ArgumentCaptor.forClass(Project.class);
        verify(projectMapper).updateById(projectCaptor.capture());
        assertThat(projectCaptor.getValue().getStatus()).isEqualTo(3);

        // 验证级联锁定：taskMapper.update 被调用，且 Task.status=BLOCKED(5)（可恢复锁定）
        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskMapper).update(taskCaptor.capture(), any());
        Task locked = taskCaptor.getValue();
        assertThat(locked.getStatus()).isEqualTo(com.promanage.common.enums.TaskStatus.BLOCKED.getCode()); // 5=BLOCKED
        assertThat(locked.getUpdaterId()).isEqualTo(operatorId);
        assertThat(locked.getUpdateTime()).isNotNull();

        verify(projectActivityService).recordActivity(projectId, operatorId, "PROJECT_ARCHIVED", "归档项目");
    }
}
