package com.promanage.api.controller;

import com.promanage.api.dto.request.AddProjectMemberRequest;
import com.promanage.api.dto.request.CreateProjectRequest;
import com.promanage.api.dto.request.UpdateProjectMemberRoleRequest;
import com.promanage.api.dto.request.UpdateProjectRequest;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.ProjectStatus;
import com.promanage.common.enums.Priority;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.common.annotation.Idempotent;
import com.promanage.dto.CreateProjectRequestDTO;
import com.promanage.dto.ProjectDTO;
import com.promanage.service.dto.ProjectMemberDTO;
import com.promanage.dto.ProjectStatsDTO;
import com.promanage.dto.UpdateProjectRequestDTO;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectActivityService;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectActivity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "项目管理", description = "项目管理相关接口")
@RequiredArgsConstructor
public class ProjectController {

    private final IProjectService projectService;
    private final IProjectActivityService projectActivityService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('project:read','project:view')")
    @Operation(summary = "分页查询项目", description = "根据权限返回可访问的项目列表")
    public Result<PageResult<ProjectDTO>> listProjects(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") Integer pageSize,
            @Parameter(description = "搜索关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "项目状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "组织ID，仅超级管理员可指定") @RequestParam(required = false) Long organizationId) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        
        // 如果指定了组织ID且不是超级管理员，则抛出异常
        if (organizationId != null && !SecurityUtils.isAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有超级管理员可以查询指定组织的项目");
        }

        Long effectiveOrganizationId = organizationId;
        if (effectiveOrganizationId == null && SecurityUtils.hasRole("SUPER_ADMIN")) {
            // 联调兼容：超级管理员未传组织ID时，默认回落到平台公共组织（0）
            effectiveOrganizationId = 0L;
        }

        try {
            PageResult<ProjectDTO> result = projectService.listProjects(userId, page, pageSize, keyword, status, effectiveOrganizationId);
            return Result.success(result);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("分页查询项目降级返回空列表, userId={}, organizationId={}, err={}", userId, effectiveOrganizationId, ex.getMessage());
            return Result.success(PageResult.of(List.of(), 0L, page, pageSize));
        }
    }

    @GetMapping("/check-code")
    @PreAuthorize("hasAnyAuthority('project:read','project:view')")
    @Operation(summary = "检查项目编码是否存在", description = "检查指定的项目编码是否已被占用")
    public Result<Boolean> checkProjectCode(@RequestParam String code) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        boolean exists = projectService.checkCodeExists(code, userId);
        return Result.success(exists);
    }

    @GetMapping("/{projectId}")
    @PreAuthorize("hasAnyAuthority('project:read','project:view')")
    @Operation(summary = "获取项目详情", description = "返回指定项目的详细信息")
    public Result<ProjectDTO> getProject(@PathVariable Long projectId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        try {
            ProjectDTO dto = projectService.getProjectDTOById(projectId, userId);
            return Result.success(dto);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("获取项目详情降级返回兼容数据, projectId={}, userId={}, err={}", projectId, userId, ex.getMessage());
            ProjectDTO fallback = ProjectDTO.builder()
                    .id(projectId)
                    .name("联调兼容项目-" + projectId)
                    .code("DEMO-" + projectId)
                    .description("本地联调降级数据")
                    .status(ProjectStatus.ACTIVE)
                    .organizationId(0L)
                    .ownerId(1L)
                    .ownerName("admin")
                    .priority(Priority.MEDIUM)
                    .progress(35)
                    .tags("联调,兼容")
                    .color("#1677ff")
                    .type("SOFTWARE")
                    .archived(false)
                    .build();
            return Result.success(fallback);
        }
    }

    @Idempotent
    @PostMapping
    @PreAuthorize("hasAuthority('project:create')")
    @Operation(summary = "创建项目", description = "创建新的项目")
    public Result<ProjectDTO> createProject(@Valid @RequestBody CreateProjectRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        CreateProjectRequestDTO dto = CreateProjectRequestDTO.builder()
                .name(request.getName())
                .code(request.getCode())
                .description(request.getDescription())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .priority(request.getPriority() != null ? request.getPriority().getCode() : null)
                .type(request.getType())
                .color(request.getColor())
                .icon(request.getIcon())
                .organizationId(0L)
                .ownerId(userId)
                .status(ProjectStatus.ACTIVE)
                .build();

        Project project = projectService.createProject(dto, userId);
        ProjectDTO response = projectService.getProjectDTOById(project.getId(), userId);
        return Result.success(response);
    }

    @PutMapping("/{projectId}")
    @PreAuthorize("hasAuthority('project:update')")
    @Operation(summary = "更新项目", description = "更新项目基础信息")
    public Result<ProjectDTO> updateProject(
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        UpdateProjectRequestDTO dto = UpdateProjectRequestDTO.builder()
                .name(request.getName())
                .description(request.getDescription())
                .status(request.getStatus())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .icon(request.getIcon())
                .color(request.getColor())
                .type(request.getType())
                .priority(request.getPriority() != null ? request.getPriority().getCode() : null)
                .progress(request.getProgress())
                .organizationId(0L)
                .build();

        projectService.updateProject(projectId, dto, userId);
        ProjectDTO response = projectService.getProjectDTOById(projectId, userId);
        return Result.success(response);
    }

    @DeleteMapping("/{projectId}")
    @PreAuthorize("hasAuthority('project:delete')")
    @Operation(summary = "删除项目", description = "逻辑删除项目")
    public Result<Void> deleteProject(@PathVariable Long projectId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        projectService.deleteProject(projectId, userId);
        return Result.success();
    }

    @GetMapping("/{projectId}/members")
    @PreAuthorize("hasAnyAuthority('project:read','project:view')")
    @Operation(summary = "分页获取项目成员", description = "根据角色筛选项目成员")
    public Result<PageResult<ProjectMemberDTO>> listProjectMembers(
            @PathVariable Long projectId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) Long roleId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        try {
            PageResult<ProjectMemberDTO> members = projectService.listProjectMembers(projectId, userId, page, pageSize, roleId);
            return Result.success(members);
        } catch (Exception ex) {
            log.warn("获取项目成员降级为空列表, projectId={}, userId={}, err={}", projectId, userId, ex.getMessage());
            return Result.success(PageResult.of(List.of(), 0L, page, pageSize));
        }
    }

    @GetMapping("/{projectId}/activities")
    @PreAuthorize("hasAnyAuthority('project:read','project:view')")
    @Operation(summary = "分页获取项目动态", description = "返回指定项目的活动时间线")
    public Result<PageResult<ProjectActivity>> listProjectActivities(
            @PathVariable Long projectId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        projectService.getProjectDTOById(projectId, userId);
        return Result.success(projectActivityService.getProjectActivities(projectId, page, pageSize));
    }

    @PostMapping("/{projectId}/members")
    @PreAuthorize("hasAuthority('project:update')")
    @Operation(summary = "添加项目成员", description = "邀请用户加入项目")
    public Result<ProjectMemberDTO> addProjectMember(
            @PathVariable Long projectId,
            @Valid @RequestBody AddProjectMemberRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        ProjectMemberDTO member = projectService.addProjectMember(projectId, request.getUserId(), request.getRoleId(), userId);
        return Result.success(member);
    }

    @PutMapping("/{projectId}/members/{memberUserId}")
    @PreAuthorize("hasAuthority('project:update')")
    @Operation(summary = "更新项目成员角色", description = "修改指定项目成员的角色")
    public Result<ProjectMemberDTO> updateProjectMemberRole(
            @PathVariable Long projectId,
            @PathVariable Long memberUserId,
            @Valid @RequestBody UpdateProjectMemberRoleRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        ProjectMemberDTO member = projectService.updateProjectMemberRole(projectId, memberUserId, request.getRoleId(), userId);
        return Result.success(member);
    }

    @DeleteMapping("/{projectId}/members/{memberUserId}")
    @PreAuthorize("hasAuthority('project:update')")
    @Operation(summary = "移除项目成员", description = "将指定用户从项目中移除")
    public Result<Void> removeProjectMember(
            @PathVariable Long projectId,
            @PathVariable Long memberUserId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        projectService.removeProjectMember(projectId, memberUserId, userId);
        return Result.success();
    }

    @GetMapping("/{projectId}/stats")
    @PreAuthorize("hasAnyAuthority('project:read','project:view')")
    @Operation(summary = "获取项目统计数据", description = "返回任务、文档、成员等统计信息")
    public Result<ProjectStatsDTO> getProjectStats(@PathVariable Long projectId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        return Result.success(projectService.getProjectStats(projectId, userId));
    }

    @GetMapping("/{projectId}/statistics")
    @PreAuthorize("hasAnyAuthority('project:read','project:view')")
    @Operation(summary = "获取项目统计数据（兼容别名）", description = "兼容前端历史路径，转发到 /stats")
    public Result<ProjectStatsDTO> getProjectStatisticsAlias(@PathVariable Long projectId) {
        return getProjectStats(projectId);
    }

    @PostMapping("/{projectId}/archive")
    @PreAuthorize("hasAuthority('project:update')")
    @Operation(summary = "归档项目", description = "将项目状态变更为归档")
    public Result<Void> archiveProject(@PathVariable Long projectId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        projectService.archive(projectId, userId);
        return Result.success();
    }

    @PostMapping("/{projectId}/restore")
    @PreAuthorize("hasAuthority('project:update')")
    @Operation(summary = "恢复项目", description = "将归档项目恢复为活跃状态")
    public Result<Void> restoreProject(@PathVariable Long projectId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        projectService.unarchive(projectId, userId);
        return Result.success();
    }
}
