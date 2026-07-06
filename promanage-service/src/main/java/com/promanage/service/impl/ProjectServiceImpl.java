package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.dto.CreateProjectRequestDTO;
import com.promanage.dto.ProjectDTO;
import com.promanage.service.dto.ProjectMemberDTO;
import com.promanage.dto.ProjectStatsDTO;
import com.promanage.dto.UpdateProjectRequestDTO;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectActivityService;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectMember;
import com.promanage.service.entity.Role;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectDtoMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.ProjectMemberMapper;
import com.promanage.service.mapper.RoleMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.IPermissionService;
import com.promanage.service.IRoleService;
import com.promanage.service.IUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 项目服务实现类。
 * <p>
 * 提供项目生命周期管理能力，包括项目 CRUD、成员协作、统计汇总与访问控制，
 * 并在关键写操作中保证权限校验与事务一致性。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectServiceImpl extends ServiceImpl<ProjectMapper, Project> implements IProjectService {

    private static final Set<Long> PROJECT_ADMIN_ROLE_IDS = Set.of(1L);

    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final RoleMapper roleMapper;
    private final IUserService userService;
    private final IRoleService roleService;
    private final IPermissionService permissionService;
    private final ProjectDtoMapper projectDtoMapper;
    private final TaskMapper taskMapper;
    private final DocumentMapper documentMapper;
    private final ChangeRequestMapper changeRequestMapper;
    private final IProjectActivityService projectActivityService;

    private Project loadActiveProject(Long projectId) {
        Project project = projectMapper.selectById(projectId);
        if (project == null || project.getDeleted()) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "项目不存在");
        }
        return project;
    }

    private User loadActiveUser(Long userId) {
        User user = userService.getById(userId);
        if (user == null || user.getDeleted()) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private void ensureProjectReadable(Long projectId, Long requesterId) {
        if (permissionService.isSuperAdmin(requesterId)) {
            return;
        }
        Project project = loadActiveProject(projectId);
        boolean allowed = permissionService.isProjectMember(requesterId, projectId)
                || permissionService.isProjectAdmin(requesterId, projectId)
                || (project.getOrganizationId() != null && permissionService.isOrganizationAdmin(requesterId, project.getOrganizationId()));
        if (!allowed) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该项目");
        }
    }

    private void ensureProjectWritable(Long projectId, Long operatorId) {
        if (permissionService.isSuperAdmin(operatorId)) {
            return;
        }
        Project project = loadActiveProject(projectId);
        if (permissionService.isProjectAdmin(operatorId, projectId)) {
            return;
        }
        if (project.getOrganizationId() != null && permissionService.isOrganizationAdmin(operatorId, project.getOrganizationId())) {
            return;
        }
        throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该项目");
    }

    private Long resolveOrganizationId(Long requestedOrganizationId, Long userId) {
        if (permissionService.isSuperAdmin(userId)) {
            if (requestedOrganizationId == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "超级管理员创建项目时必须指定组织");
            }
            return requestedOrganizationId;
        }
        User user = loadActiveUser(userId);
        if (user.getOrganizationId() == null) {
            throw new BusinessException(ResultCode.FORBIDDEN, "当前用户未关联组织，无法创建项目");
        }
        if (requestedOrganizationId != null && !Objects.equals(requestedOrganizationId, user.getOrganizationId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权为其他组织创建项目");
        }
        return user.getOrganizationId();
    }

    private void ensureProjectCodeUnique(String code, Long organizationId, Long ignoreProjectId) {
        if (StringUtils.isBlank(code)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目编码不能为空");
        }
        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Project::getCode, code);
        if (organizationId != null) {
            wrapper.eq(Project::getOrganizationId, organizationId);
        }
        if (ignoreProjectId != null) {
            wrapper.ne(Project::getId, ignoreProjectId);
        }
        if (projectMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目编码已存在");
        }
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "结束日期不能早于开始日期");
        }
    }

    /**
     * 单条查询场景的 toMemberDto（不构成 N+1，直接查 user + role）。
     * 列表场景请使用 {@link #toMemberDto(ProjectMember, Map, Map)} 配合批量预加载。
     */
    private ProjectMemberDTO toMemberDto(ProjectMember member) {
        Map<Long, User> userMap = member.getUserId() == null
                ? Collections.emptyMap()
                : userService.getByIds(Collections.singletonList(member.getUserId()));
        Map<Long, Role> roleMap = member.getRoleId() == null
                ? Collections.emptyMap()
                : loadRolesByIds(Collections.singletonList(member.getRoleId()));
        return toMemberDto(member, userMap, roleMap);
    }

    private ProjectMemberDTO toMemberDto(ProjectMember member, Map<Long, User> userMap, Map<Long, Role> roleMap) {
        ProjectMemberDTO dto = new ProjectMemberDTO();
        dto.setId(member.getId());
        dto.setProjectId(member.getProjectId());
        dto.setUserId(member.getUserId());
        dto.setRoleId(member.getRoleId());
        dto.setJoinTime(member.getJoinTime());
        dto.setStatus(member.getStatus());
        if (member.getUserId() != null) {
            User user = userMap.get(member.getUserId());
            if (user != null) {
                dto.setUsername(user.getUsername());
                dto.setRealName(user.getRealName());
                dto.setEmail(user.getEmail());
                dto.setAvatar(user.getAvatar());
            }
        }
        if (member.getRoleId() != null) {
            Role role = roleMap.get(member.getRoleId());
            if (role != null) {
                dto.setRoleName(role.getRoleName());
                dto.setRoleCode(role.getRoleCode());
            }
        }
        return dto;
    }

    /**
     * 批量查询角色并返回 ID -> Role 映射。
     * IRoleService 未提供批量查询，这里直接走 RoleMapper（继承 MyBatis-Plus BaseMapper）。
     */
    private Map<Long, Role> loadRolesByIds(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> uniqueIds = roleIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (uniqueIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Role> roles = roleMapper.selectBatchIds(uniqueIds);
        return roles.stream()
                .filter(r -> r != null && !r.getDeleted())
                .collect(Collectors.toMap(Role::getId, r -> r));
    }

    private void ensureOwnerMembership(Project project, Long operatorId) {
        if (project.getOwnerId() == null) {
            return;
        }
        LambdaQueryWrapper<ProjectMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProjectMember::getProjectId, project.getId())
               .eq(ProjectMember::getUserId, project.getOwnerId());
        if (projectMemberMapper.selectCount(wrapper) == 0) {
            ProjectMember ownerMember = new ProjectMember();
            ownerMember.setProjectId(project.getId());
            ownerMember.setUserId(project.getOwnerId());
            ownerMember.setRoleId(PROJECT_ADMIN_ROLE_IDS.iterator().next());
            ownerMember.setJoinTime(LocalDateTime.now());
            ownerMember.setStatus(1);
            ownerMember.setCreatorId(operatorId);
            ownerMember.setUpdaterId(operatorId);
            projectMemberMapper.insert(ownerMember);
        }
    }

    /**
     * 单条查询场景的 enrich（不构成 N+1，直接查 owner）。
     * 列表场景请使用 {@link #enrichDto(Project, Map)} 配合批量预加载。
     */
    private ProjectDTO enrichDto(Project project) {
        Map<Long, User> ownerMap = project.getOwnerId() == null
                ? Collections.emptyMap()
                : userService.getByIds(Collections.singletonList(project.getOwnerId()));
        return enrichDto(project, ownerMap);
    }

    private ProjectDTO enrichDto(Project project, Map<Long, User> ownerMap) {
        ProjectDTO dto = projectDtoMapper.toDto(project);
        if (project.getOwnerId() != null) {
            User owner = ownerMap.get(project.getOwnerId());
            if (owner != null) {
                dto.setOwnerName(owner.getRealName());
            }
        }
        return dto;
    }

    @Override
    public PageResult<ProjectDTO> listProjects(Long requesterId, Integer page, Integer pageSize, String keyword, Integer status, Long organizationId) {
        int currentPage = page == null || page < 1 ? 1 : page;
        int size = pageSize == null || pageSize < 1 ? 20 : pageSize;

        Long scopedOrganizationId = resolveOrganizationId(organizationId, requesterId);

        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Project::getOrganizationId, scopedOrganizationId);

        if (StringUtils.isNotBlank(keyword)) {
            wrapper.and(w -> w.like(Project::getName, keyword)
                    .or().like(Project::getCode, keyword));
        }
        if (status != null) {
            wrapper.eq(Project::getStatus, status);
        }
        wrapper.orderByDesc(Project::getUpdateTime);

        IPage<Project> pageResult = projectMapper.selectPage(new Page<>(currentPage, size), wrapper);
        List<Project> records = pageResult.getRecords();

        // 批量预加载 owner，避免 N+1 查询
        List<Long> ownerIds = records.stream()
                .map(Project::getOwnerId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, User> ownerMap = ownerIds.isEmpty()
                ? Collections.emptyMap()
                : userService.getByIds(ownerIds);

        List<ProjectDTO> dtoList = records.stream()
                .map(p -> enrichDto(p, ownerMap))
                .collect(Collectors.toList());
        return PageResult.of(dtoList, pageResult.getTotal(), currentPage, size);
    }

    @Override
    public Project getProjectById(Long projectId, Long requesterId) {
        ensureProjectReadable(projectId, requesterId);
        return loadActiveProject(projectId);
    }

    @Override
    public ProjectDTO getProjectDTOById(Long projectId, Long requesterId) {
        ensureProjectReadable(projectId, requesterId);
        Project project = loadActiveProject(projectId);
        return enrichDto(project);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Project createProject(CreateProjectRequestDTO request, Long creatorId) {
        Long operatorId = Optional.ofNullable(creatorId)
                .orElseGet(() -> SecurityUtils.getCurrentUserId().orElse(null));
        if (operatorId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        Long organizationId = resolveOrganizationId(request.getOrganizationId(), operatorId);
        ensureProjectCodeUnique(request.getCode(), organizationId, null);
        validateDates(request.getStartDate(), request.getEndDate());

        Project project = projectDtoMapper.toEntity(request);
        project.setOrganizationId(organizationId);
        project.setStatus(request.getStatus() != null ? request.getStatus().getCode() : 1);
        project.setCreatorId(operatorId);
        project.setUpdaterId(operatorId);
        project.setCreateTime(LocalDateTime.now());
        project.setUpdateTime(LocalDateTime.now());
        projectMapper.insert(project);

        if (project.getOwnerId() != null) {
            ensureOwnerMembership(project, operatorId);
        }

        projectActivityService.recordActivity(project.getId(), operatorId, "PROJECT_CREATED", "创建项目");
        return project;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Project updateProject(Long projectId, UpdateProjectRequestDTO request, Long updaterId) {
        Long operatorId = Optional.ofNullable(updaterId)
                .orElseGet(() -> SecurityUtils.getCurrentUserId().orElse(null));
        if (operatorId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        ensureProjectWritable(projectId, operatorId);
        Project existing = loadActiveProject(projectId);

        if (StringUtils.isNotBlank(request.getCode()) && !Objects.equals(request.getCode(), existing.getCode())) {
            ensureProjectCodeUnique(request.getCode(), existing.getOrganizationId(), projectId);
        }
        validateDates(request.getStartDate(), request.getEndDate());

        projectDtoMapper.updateEntity(request, existing);
        if (request.getOrganizationId() != null && !Objects.equals(request.getOrganizationId(), existing.getOrganizationId())) {
            Long scopedOrganizationId = resolveOrganizationId(request.getOrganizationId(), operatorId);
            existing.setOrganizationId(scopedOrganizationId);
        }
        existing.setUpdaterId(operatorId);
        existing.setUpdateTime(LocalDateTime.now());
        projectMapper.updateById(existing);

        ensureOwnerMembership(existing, operatorId);
        projectActivityService.recordActivity(projectId, operatorId, "PROJECT_UPDATED", "更新项目信息");
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(Long projectId, Long deleterId) {
        Long operatorId = Optional.ofNullable(deleterId)
                .orElseGet(() -> SecurityUtils.getCurrentUserId().orElse(null));
        if (operatorId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        ensureProjectWritable(projectId, operatorId);
        loadActiveProject(projectId);
        int updated = projectMapper.update(null, new LambdaUpdateWrapper<Project>()
                .eq(Project::getId, projectId)
                .eq(Project::getDeleted, false)
                .set(Project::getDeleted, true)
                .set(Project::getDeletedBy, operatorId)
                .set(Project::getUpdaterId, operatorId)
                .set(Project::getUpdateTime, LocalDateTime.now()));
        if (updated <= 0) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "项目不存在");
        }
        projectActivityService.recordActivity(projectId, operatorId, "PROJECT_DELETED", "删除项目");
    }

    @Override
    public ProjectStatsDTO getProjectStats(Long projectId, Long requesterId) {
        ensureProjectReadable(projectId, requesterId);
        loadActiveProject(projectId);

        long taskCount = taskMapper.selectCount(new LambdaQueryWrapper<com.promanage.service.entity.Task>()
                .eq(com.promanage.service.entity.Task::getProjectId, projectId));
        long documentCount = documentMapper.selectCount(new LambdaQueryWrapper<com.promanage.service.entity.Document>()
                .eq(com.promanage.service.entity.Document::getProjectId, projectId));
        long memberCount = projectMemberMapper.selectCount(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId));
        long changeRequestCount = changeRequestMapper.selectCount(new LambdaQueryWrapper<com.promanage.service.entity.ChangeRequest>()
                .eq(com.promanage.service.entity.ChangeRequest::getProjectId, projectId));

        long completedTasks = taskMapper.selectCount(new LambdaQueryWrapper<com.promanage.service.entity.Task>()
                .eq(com.promanage.service.entity.Task::getProjectId, projectId)
                .eq(com.promanage.service.entity.Task::getStatus, 3));
        long inProgressTasks = taskMapper.selectCount(new LambdaQueryWrapper<com.promanage.service.entity.Task>()
                .eq(com.promanage.service.entity.Task::getProjectId, projectId)
                .eq(com.promanage.service.entity.Task::getStatus, 2));
        long pendingTasks = taskMapper.selectCount(new LambdaQueryWrapper<com.promanage.service.entity.Task>()
                .eq(com.promanage.service.entity.Task::getProjectId, projectId)
                .eq(com.promanage.service.entity.Task::getStatus, 1));

        ProjectStatsDTO stats = new ProjectStatsDTO();
        stats.setProjectId(projectId);
        stats.setTotalTasks((int) taskCount);
        stats.setCompletedTasks((int) completedTasks);
        stats.setInProgressTasks((int) inProgressTasks);
        stats.setPendingTasks((int) pendingTasks);
        stats.setMemberCount((int) memberCount);
        stats.setTotalDocuments((int) documentCount);
        stats.setChangeRequests((int) changeRequestCount);
        stats.setProgressPercentage(taskCount > 0 ? (double) completedTasks / taskCount * 100 : 0.0);
        return stats;
    }

    @Override
    public PageResult<ProjectMemberDTO> listProjectMembers(Long projectId, Long requesterId, Integer page, Integer pageSize, Long roleId) {
        ensureProjectReadable(projectId, requesterId);
        int currentPage = page == null || page < 1 ? 1 : page;
        int size = pageSize == null || pageSize < 1 ? 20 : pageSize;

        LambdaQueryWrapper<ProjectMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProjectMember::getProjectId, projectId);
        if (roleId != null) {
            wrapper.eq(ProjectMember::getRoleId, roleId);
        }
        wrapper.orderByAsc(ProjectMember::getJoinTime);

        IPage<ProjectMember> memberPage = projectMemberMapper.selectPage(new Page<>(currentPage, size), wrapper);
        List<ProjectMember> records = memberPage.getRecords();

        // 批量预加载 user + role，避免 N+1 查询
        List<Long> userIds = records.stream()
                .map(ProjectMember::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, User> userMap = userIds.isEmpty()
                ? Collections.emptyMap()
                : userService.getByIds(userIds);

        List<Long> roleIds = records.stream()
                .map(ProjectMember::getRoleId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Role> roleMap = loadRolesByIds(roleIds);

        List<ProjectMemberDTO> dtoList = records.stream()
                .map(m -> toMemberDto(m, userMap, roleMap))
                .collect(Collectors.toList());
        return PageResult.of(dtoList, memberPage.getTotal(), currentPage, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProjectMemberDTO addProjectMember(Long projectId, Long userId, Long roleId, Long operatorId) {
        Long actorId = Optional.ofNullable(operatorId)
                .orElseGet(() -> SecurityUtils.getCurrentUserId().orElse(null));
        if (actorId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (roleId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色ID不能为空");
        }
        ensureProjectWritable(projectId, actorId);

        Project project = loadActiveProject(projectId);
        User targetUser = loadActiveUser(userId);
        if (project.getOrganizationId() != null && !Objects.equals(project.getOrganizationId(), targetUser.getOrganizationId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "用户不属于该项目所在组织");
        }

        ProjectMember existingMember = projectMemberMapper.selectWithDeleted(projectId, userId);
        if (existingMember != null) {
            if (!existingMember.getDeleted()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "用户已经是项目成员");
            }
            LocalDateTime now = LocalDateTime.now();
            projectMemberMapper.restoreMember(existingMember.getId(), roleId, now, actorId, now);
            
            ProjectMember restored = projectMemberMapper.selectById(existingMember.getId());
            projectActivityService.recordActivity(projectId, actorId, "MEMBER_ADDED", "添加项目成员");
            return toMemberDto(restored);
        }

        ProjectMember member = new ProjectMember();
        member.setProjectId(projectId);
        member.setUserId(userId);
        member.setRoleId(roleId);
        member.setJoinTime(LocalDateTime.now());
        member.setStatus(1);
        member.setCreatorId(actorId);
        member.setUpdaterId(actorId);
        projectMemberMapper.insert(member);

        projectActivityService.recordActivity(projectId, actorId, "MEMBER_ADDED", "添加项目成员");
        return toMemberDto(member);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProjectMemberDTO updateProjectMemberRole(Long projectId, Long userId, Long roleId, Long operatorId) {
        Long actorId = Optional.ofNullable(operatorId)
                .orElseGet(() -> SecurityUtils.getCurrentUserId().orElse(null));
        if (actorId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (roleId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色ID不能为空");
        }

        ensureProjectWritable(projectId, actorId);

        Role role = roleService.getById(roleId);
        if (role == null || role.getDeleted()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在");
        }

        LambdaQueryWrapper<ProjectMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProjectMember::getProjectId, projectId)
               .eq(ProjectMember::getUserId, userId);
        ProjectMember member = projectMemberMapper.selectOne(wrapper);
        if (member == null || member.getDeleted()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "项目成员不存在");
        }

        member.setRoleId(roleId);
        member.setUpdaterId(actorId);
        member.setUpdateTime(LocalDateTime.now());
        projectMemberMapper.updateById(member);

        projectActivityService.recordActivity(projectId, actorId, "MEMBER_ROLE_UPDATED", "更新项目成员角色");
        return toMemberDto(member);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeProjectMember(Long projectId, Long userId, Long operatorId) {
        Long actorId = Optional.ofNullable(operatorId)
                .orElseGet(() -> SecurityUtils.getCurrentUserId().orElse(null));
        if (actorId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        ensureProjectWritable(projectId, actorId);

        LambdaQueryWrapper<ProjectMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProjectMember::getProjectId, projectId)
               .eq(ProjectMember::getUserId, userId);
        ProjectMember member = projectMemberMapper.selectOne(wrapper);
        if (member == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "项目成员不存在");
        }
        if (Objects.equals(member.getUserId(), loadActiveProject(projectId).getOwnerId())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "不能移除项目负责人");
        }
        projectMemberMapper.deleteById(member.getId());
        projectActivityService.recordActivity(projectId, actorId, "MEMBER_REMOVED", "移除项目成员");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void archive(Long projectId, Long operatorId) {
        Long actorId = Optional.ofNullable(operatorId)
                .orElseGet(() -> SecurityUtils.getCurrentUserId().orElse(null));
        if (actorId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        ensureProjectWritable(projectId, actorId);
        Project project = loadActiveProject(projectId);
        project.setStatus(3);
        project.setUpdaterId(actorId);
        project.setUpdateTime(LocalDateTime.now());
        projectMapper.updateById(project);
        // B3: 级联锁定所有未完成任务（BLOCKED=5，可恢复；不用 CANCELLED=4 因为那是终态）
        Task lockUpdate = new Task();
        lockUpdate.setStatus(com.promanage.common.enums.TaskStatus.BLOCKED.getCode()); // 5=BLOCKED
        lockUpdate.setUpdaterId(actorId);
        lockUpdate.setUpdateTime(LocalDateTime.now());
        taskMapper.update(lockUpdate, new LambdaQueryWrapper<Task>()
                .eq(Task::getProjectId, projectId)
                .ne(Task::getStatus, 3) // 排除已完成
                .eq(Task::getDeleted, false));
        log.info("项目 {} 归档，已锁定未完成任务", projectId);
        projectActivityService.recordActivity(projectId, actorId, "PROJECT_ARCHIVED", "归档项目");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unarchive(Long projectId, Long operatorId) {
        Long actorId = Optional.ofNullable(operatorId)
                .orElseGet(() -> SecurityUtils.getCurrentUserId().orElse(null));
        if (actorId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        ensureProjectWritable(projectId, actorId);
        Project project = loadActiveProject(projectId);
        if (!Objects.equals(project.getStatus(), 3)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目未处于归档状态");
        }
        // B3 注意：归档时任务被锁定(status=4)，取消归档不自动恢复——需 PM 手动评估
        project.setStatus(1);
        project.setUpdaterId(actorId);
        project.setUpdateTime(LocalDateTime.now());
        projectMapper.updateById(project);
        projectActivityService.recordActivity(projectId, actorId, "PROJECT_UNARCHIVED", "取消归档项目");
    }

    @Override
    public boolean isProjectAdmin(Long projectId, Long userId) {
        return permissionService.isProjectAdmin(userId, projectId);
    }

    @Override
    public boolean isProjectMember(Long projectId, Long userId) {
        return permissionService.isProjectMember(userId, projectId);
    }

    @Override
    public boolean isMemberOrAdmin(Long projectId, Long userId) {
        return isProjectMember(projectId, userId) || isProjectAdmin(projectId, userId);
    }

    @Override
    @Deprecated
    public List<ProjectMemberDTO> listMembersByRole(Long projectId, Long userId, Long roleId) {
        PageResult<ProjectMemberDTO> result = listProjectMembers(projectId, userId, 1, Integer.MAX_VALUE, roleId);
        return result.getList() == null ? Collections.emptyList() : result.getList();
    }

    @Override
    @Deprecated
    public PageResult<Project> listUserProjects(Long userId, Integer page, Integer pageSize, Integer status, String keyword) {
        PageResult<ProjectDTO> dtoResult = listProjects(userId, page, pageSize, keyword, status, null);
        List<Project> projects = dtoResult.getList() == null ? Collections.emptyList() : dtoResult.getList().stream()
                .map(dto -> {
                    Project project = new Project();
                    project.setId(dto.getId());
                    project.setName(dto.getName());
                    project.setCode(dto.getCode());
                    project.setDescription(dto.getDescription());
                    project.setStatus(dto.getStatus() != null ? dto.getStatus().getCode() : null);
                    project.setOwnerId(dto.getOwnerId());
                    project.setOrganizationId(dto.getOrganizationId());
                    project.setStartDate(dto.getStartDate());
                    project.setEndDate(dto.getEndDate());
                    project.setPriority(dto.getPriority() != null ? dto.getPriority().getCode() : null);
                    project.setProgress(dto.getProgress());
                    project.setTags(dto.getTags());
                    project.setIcon(dto.getIcon());
                    project.setColor(dto.getColor());
                    project.setType(dto.getType());
                    project.setCreateTime(dto.getCreatedAt());
                    project.setUpdateTime(dto.getUpdatedAt());
                    return project;
                })
                .collect(Collectors.toList());
        return PageResult.of(projects, dtoResult.getTotal(), dtoResult.getPage(), dtoResult.getPageSize());
    }

    @Override
    @Deprecated
    public PageResult<Project> listUserProjects(Long userId, Integer page, Integer pageSize, Integer status) {
        return listUserProjects(userId, page, pageSize, status, null);
    }

    @Override
    public boolean checkCodeExists(String code, Long requesterId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        Long organizationId = null;
        try {
            organizationId = resolveOrganizationId(null, requesterId);
        } catch (Exception e) {
            log.warn("检查项目编码时获取组织ID失败, code={}, requesterId={}, err={}", code, requesterId, e.getMessage());
        }

        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Project::getCode, code);
        if (organizationId != null) {
            wrapper.eq(Project::getOrganizationId, organizationId);
        }
        return projectMapper.selectCount(wrapper) > 0;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Project> listByIds(java.util.Collection<? extends java.io.Serializable> projectIds) {
        log.info("批量查询项目, projectIds={}", projectIds);
        
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        
        try {
            return baseMapper.selectByIds(projectIds);
        } catch (Exception e) {
            log.error("批量查询项目失败, projectIds={}", projectIds, e);
            return Collections.emptyList();
        }
    }
}
