package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentFolder;
import com.promanage.service.entity.FolderShare;
import com.promanage.service.entity.Project;
import com.promanage.service.mapper.DocumentFolderMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IFolderShareService;
import com.promanage.service.IPermissionService;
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
 *   <li>文件夹分享权限验证</li>
 * </ul>
 * </p>
 */
@Slf4j
@Service
public class DocumentPermissionService {

    private final IProjectService projectService;
    private final IPermissionService permissionService;
    private final DocumentMapper documentMapper;
    private final IFolderShareService folderShareService;
    private final DocumentFolderMapper documentFolderMapper;

    public DocumentPermissionService(
            final IProjectService projectService,
            final IPermissionService permissionService,
            @Lazy final DocumentMapper documentMapper,
            final IFolderShareService folderShareService,
            final DocumentFolderMapper documentFolderMapper
    ) {
        this.projectService = projectService;
        this.permissionService = permissionService;
        this.documentMapper = documentMapper;
        this.folderShareService = folderShareService;
        this.documentFolderMapper = documentFolderMapper;
    }

    /**
     * 验证文档访问权限（读取）。
     * <p>
     * 优先检查项目成员/管理员权限；如果用户不是项目成员，
     * 则回退到文件夹分享权限检查（READ 及以上）。
     * </p>
     */
    public void validateDocumentAccess(final Long documentId, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        final Document document = getDocumentWithoutView(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        // 项目管理员始终有权限
        if (hasProjectAdminPermission(document.getProjectId(), userId)) {
            return;
        }

        // 项目成员有权限
        if (isProjectMember(document.getProjectId(), userId)) {
            return;
        }

        // 回退：检查文件夹分享权限（READ 及以上）
        if (document.getFolderId() != null
                && folderShareService.hasFolderPermission(userId, document.getFolderId(), "READ")) {
            return;
        }

        throw new BusinessException(ResultCode.FORBIDDEN, "无权访问此文档");
    }

    /**
     * 验证文档更新权限。
     * <p>
     * 项目管理员始终通过。文档创建者在项目内可更新。
     * 非项目成员可通过文件夹 WRITE 分享获得更新权限。
     * </p>
     */
    public void validateDocumentUpdateAccess(final Long documentId, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        final Document document = getDocumentWithoutView(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        // 项目管理员始终通过
        if (hasProjectAdminPermission(document.getProjectId(), userId)) {
            return;
        }

        // 文档创建者且是项目成员可更新
        if (userId.equals(document.getCreatorId()) && isProjectMember(document.getProjectId(), userId)) {
            return;
        }

        // 回退：检查文件夹分享权限（WRITE 及以上）
        if (document.getFolderId() != null
                && folderShareService.hasFolderPermission(userId, document.getFolderId(), "WRITE")) {
            return;
        }

        throw new BusinessException(ResultCode.FORBIDDEN, "无权更新此文档");
    }

    /**
     * 验证文档删除权限
     */
    public void validateDocumentDeleteAccess(final Long documentId, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        final Document document = getDocumentWithoutView(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        validateProjectDeleteAccess(document.getProjectId(), userId);

        if (!userId.equals(document.getCreatorId())
                && !hasProjectAdminPermission(document.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权删除此文档");
        }
    }

    /**
     * 验证项目访问权限
     */
    public void validateProjectAccess(final Long projectId, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        final Project project = projectService.getById(projectId);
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
    public void validateProjectCreateAccess(final Long projectId, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        final Project project = projectService.getById(projectId);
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
    public void validateProjectUpdateAccess(final Long projectId, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        final Project project = projectService.getById(projectId);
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
    public void validateProjectDeleteAccess(final Long projectId, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        final Project project = projectService.getById(projectId);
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
    public void validateCreatorAccess(final Long creatorId, final Long userId) {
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
     * 通过外部分享令牌验证文档访问权限。
     * <p>
     * 外部分享令牌访问默认只读，除非分享的 permission_level
     * 明确为 WRITE 或 ADMIN。
     * </p>
     *
     * @param documentId 文档ID
     * @param shareToken 外部分享令牌
     * @return 验证通过后返回对应的 FolderShare，调用方可据此判断读写权限
     */
    public FolderShare validateExternalShareAccess(final Long documentId, final String shareToken) {
        final FolderShare share = folderShareService.validateShareAccess(shareToken);

        final Document document = getDocumentWithoutView(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        if (!share.getFolderId().equals(document.getFolderId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "分享链接不适用于此文档所在文件夹");
        }

        return share;
    }

    /**
     * 检查用户是否是项目成员
     */
    public boolean isProjectMember(final Long projectId, final Long userId) {
        if (projectId == null || userId == null) {
            return false;
        }
        return permissionService.isProjectMember(userId, projectId);
    }

    /**
     * 检查用户是否是项目管理员
     */
    public boolean hasProjectAdminPermission(final Long projectId, final Long userId) {
        if (projectId == null || userId == null) {
            return false;
        }
        return permissionService.isProjectAdmin(userId, projectId);
    }

    /**
     * 检查用户是否是系统管理员
     */
    public boolean hasSystemAdminPermission(final Long userId) {
        return userId != null && permissionService.isSuperAdmin(userId);
    }

    /**
     * 检查用户是否可以管理文件夹的分享（系统管理员、文件夹创建者或项目管理员）
     */
    public boolean canManageFolderShare(final Long userId, final Long folderId) {
        if (userId == null || folderId == null) {
            return false;
        }
        if (hasSystemAdminPermission(userId)) {
            return true;
        }
        final DocumentFolder folder = documentFolderMapper.selectById(folderId);
        if (folder == null || folder.getDeleted()) {
            return false;
        }
        return userId.equals(folder.getCreatorId()) || hasProjectAdminPermission(folder.getProjectId(), userId);
    }

    /**
     * 获取文档（不增加浏览次数）
     * 注意：此方法仅为权限验证服务内部使用
     */
    private Document getDocumentWithoutView(final Long id) {
        if (id == null) {
            return null;
        }
        return documentMapper.selectById(id);
    }
}
