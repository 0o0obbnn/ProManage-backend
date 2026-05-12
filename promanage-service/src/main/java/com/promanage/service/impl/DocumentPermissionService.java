package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Project;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.service.IPermissionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

/**
 * 文档权限服务。
 * <p>
 * 负责文档相关的权限验证，包括：
 * <ul>
 *   <li>文档访问权限验证</li>
 *   <li>文档更新权限验证</li>
 *   <li>文档删除权限验证</li>
 *   <li>项目权限验证</li>
 *   <li>创建者权限验证</li>
 * </ul>
 * </p>
 */
@Slf4j
@Service
public class DocumentPermissionService {

    private final IProjectService projectService;
    private final IPermissionService permissionService;
    private final DocumentMapper documentMapper;

    public DocumentPermissionService(
            IProjectService projectService,
            IPermissionService permissionService,
            @Lazy DocumentMapper documentMapper
    ) {
        this.projectService = projectService;
        this.permissionService = permissionService;
        this.documentMapper = documentMapper;
    }

    /**
     * 验证文档访问权限
     */
    public void validateDocumentAccess(Long documentId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        Document document = getDocumentWithoutView(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        validateProjectAccess(document.getProjectId(), userId);
    }

    /**
     * 验证文档更新权限
     */
    public void validateDocumentUpdateAccess(Long documentId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        Document document = getDocumentWithoutView(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        validateProjectUpdateAccess(document.getProjectId(), userId);

        if (!userId.equals(document.getCreatorId())) {
            if (!hasProjectAdminPermission(document.getProjectId(), userId)) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权更新此文档");
            }
        }
    }

    /**
     * 验证文档删除权限
     */
    public void validateDocumentDeleteAccess(Long documentId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        Document document = getDocumentWithoutView(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        validateProjectDeleteAccess(document.getProjectId(), userId);

        if (!userId.equals(document.getCreatorId())) {
            if (!hasProjectAdminPermission(document.getProjectId(), userId)) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权删除此文档");
            }
        }
    }

    /**
     * 验证项目访问权限
     */
    public void validateProjectAccess(Long projectId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        Project project = projectService.getById(projectId);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "项目不存在");
        }

        if (!isProjectMember(projectId, userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问此项目");
        }
    }

    /**
     * 验证项目创建权限
     */
    public void validateProjectCreateAccess(Long projectId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        Project project = projectService.getById(projectId);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "项目不存在");
        }

        if (!isProjectMember(projectId, userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权在此项目中创建文档");
        }
    }

    /**
     * 验证项目更新权限
     */
    public void validateProjectUpdateAccess(Long projectId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        Project project = projectService.getById(projectId);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "项目不存在");
        }

        if (!isProjectMember(projectId, userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权更新此项目");
        }
    }

    /**
     * 验证项目删除权限
     */
    public void validateProjectDeleteAccess(Long projectId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        Project project = projectService.getById(projectId);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "项目不存在");
        }

        if (!hasProjectAdminPermission(projectId, userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权删除此项目中的文档");
        }
    }

    /**
     * 验证创建者访问权限
     */
    public void validateCreatorAccess(Long creatorId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        if (userId.equals(creatorId)) {
            return;
        }

        if (!hasSystemAdminPermission(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权查看此用户的文档");
        }
    }

    /**
     * 检查用户是否是项目成员
     */
    public boolean isProjectMember(Long projectId, Long userId) {
        if (projectId == null || userId == null) {
            return false;
        }
        return permissionService.isProjectMember(userId, projectId);
    }

    /**
     * 检查用户是否是项目管理员
     */
    public boolean hasProjectAdminPermission(Long projectId, Long userId) {
        if (projectId == null || userId == null) {
            return false;
        }
        return permissionService.isProjectAdmin(userId, projectId);
    }

    /**
     * 检查用户是否是系统管理员
     */
    public boolean hasSystemAdminPermission(Long userId) {
        if (userId == null) {
            return false;
        }
        return permissionService.isSuperAdmin(userId);
    }

    /**
     * 获取文档（不增加浏览次数）
     * 注意：此方法仅为权限验证服务内部使用
     */
    private Document getDocumentWithoutView(Long id) {
        if (id == null) {
            return null;
        }
        return documentMapper.selectById(id);
    }
}
