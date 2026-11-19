package com.promanage.service.aspect;

import java.util.Locale;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.dto.CreateProjectRequestDTO;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.ILicenseService;
import com.promanage.service.IPermissionService;
import com.promanage.service.IUserService;
import com.promanage.service.dto.request.CreateDocumentRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.License;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 商业版资源额度拦截切面
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class LicenseQuotaAspect {

    private final ILicenseService licenseService;
    private final IPermissionService permissionService;
    private final IUserService userService;
    private final ProjectMapper projectMapper;
    private final DocumentMapper documentMapper;
    private final TaskMapper taskMapper;

    @Before("execution(* com.promanage.service.impl.ProjectServiceImpl.createProject(..))")
    public void checkProjectQuota(final JoinPoint joinPoint) {
        final Object[] args = joinPoint.getArgs();
        final CreateProjectRequestDTO request = args.length > 0 ? (CreateProjectRequestDTO) args[0] : null;
        final Long creatorId = args.length > 1 ? (Long) args[1] : null;

        final Long orgId = resolveProjectOrgId(request, creatorId);
        if (orgId == null) {
            return;
        }
        checkQuota(orgId, "PROJECT");
    }

    @Before("execution(* com.promanage.service.impl.DocumentServiceImpl.createDocument(..))")
    public void checkDocumentQuota(final JoinPoint joinPoint) {
        final Object[] args = joinPoint.getArgs();
        final Long projectId = args.length > 0 ? (Long) args[0] : null;
        final Long orgId = resolveDocumentOrgId(projectId);
        if (orgId == null) {
            return;
        }
        checkQuota(orgId, "DOCUMENT");
    }

    @Before("execution(* com.promanage.service.impl.TaskServiceImpl.createTask(..))")
    public void checkTaskQuota(final JoinPoint joinPoint) {
        final Object[] args = joinPoint.getArgs();
        final Task task = args.length > 0 ? (Task) args[0] : null;
        final Long orgId = resolveTaskOrgId(task);
        if (orgId == null) {
            return;
        }
        checkQuota(orgId, "TASK");
    }

    private Long resolveProjectOrgId(final CreateProjectRequestDTO request, final Long creatorId) {
        final Long operatorId = creatorId != null ? creatorId : SecurityUtils.getCurrentUserId().orElse(null);
        if (operatorId != null) {
            if (permissionService.isSuperAdmin(operatorId)) {
                return request != null ? request.getOrganizationId() : null;
            }
            final User user = userService.getById(operatorId);
            if (user != null && user.getOrganizationId() != null) {
                return user.getOrganizationId();
            }
        }
        return request != null ? request.getOrganizationId() : null;
    }

    private Long resolveDocumentOrgId(final Long projectId) {
        if (projectId != null) {
            final Project project = projectMapper.selectById(projectId);
            if (project != null) {
                return project.getOrganizationId();
            }
        }
        return null;
    }

    private Long resolveTaskOrgId(final Task task) {
        if (task != null && task.getProjectId() != null) {
            final Project project = projectMapper.selectById(task.getProjectId());
            if (project != null) {
                return project.getOrganizationId();
            }
        }
        return null;
    }

    private void checkQuota(final Long organizationId, final String resourceType) {
        final License license = licenseService.ensureTrialLicense(organizationId, null);
        if (license == null) {
            return;
        }

        if (!"ACTIVE".equals(license.getStatus()) && !"TRIAL".equals(license.getStatus())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "组织许可证状态不可用: " + license.getStatus());
        }

        final String planType = license.getPlanType() != null ? license.getPlanType().toUpperCase(Locale.ROOT) : "FREE";
        
        int maxQuota = Integer.MAX_VALUE;
        long currentCount = 0;
        String resourceName = "";

        if ("PROJECT".equals(resourceType)) {
            resourceName = "项目";
            if ("FREE".equals(planType)) {
                maxQuota = 5;
            } else if ("TRIAL".equals(planType)) {
                maxQuota = 10;
            }
            if (maxQuota != Integer.MAX_VALUE) {
                currentCount = projectMapper.selectCount(new LambdaQueryWrapper<Project>()
                        .eq(Project::getOrganizationId, organizationId)
                        .eq(Project::getDeleted, false));
            }
        } else if ("DOCUMENT".equals(resourceType)) {
            resourceName = "文档";
            if ("FREE".equals(planType)) {
                maxQuota = 50;
            } else if ("TRIAL".equals(planType)) {
                maxQuota = 100;
            }
            if (maxQuota != Integer.MAX_VALUE) {
                final List<Project> projects = projectMapper.selectList(new LambdaQueryWrapper<Project>()
                        .eq(Project::getOrganizationId, organizationId)
                        .eq(Project::getDeleted, false));
                if (!projects.isEmpty()) {
                    final List<Long> projectIds = projects.stream().map(Project::getId).collect(Collectors.toList());
                    currentCount = documentMapper.selectCount(new LambdaQueryWrapper<Document>()
                            .in(Document::getProjectId, projectIds)
                            .eq(Document::getDeleted, false));
                }
            }
        } else if ("TASK".equals(resourceType)) {
            resourceName = "任务";
            if ("FREE".equals(planType)) {
                maxQuota = 100;
            } else if ("TRIAL".equals(planType)) {
                maxQuota = 200;
            }
            if (maxQuota != Integer.MAX_VALUE) {
                final List<Project> projects = projectMapper.selectList(new LambdaQueryWrapper<Project>()
                        .eq(Project::getOrganizationId, organizationId)
                        .eq(Project::getDeleted, false));
                if (!projects.isEmpty()) {
                    final List<Long> projectIds = projects.stream().map(Project::getId).collect(Collectors.toList());
                    currentCount = taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                            .in(Task::getProjectId, projectIds)
                            .eq(Task::getDeleted, false));
                }
            }
        }

        if (currentCount >= maxQuota) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, 
                    String.format("创建%s失败，%s数已达当前套餐配额上限：%d", resourceName, resourceName, maxQuota));
        }
    }
}
