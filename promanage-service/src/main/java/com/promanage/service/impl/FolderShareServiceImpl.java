package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.FolderShare;
import com.promanage.service.mapper.FolderShareMapper;
import com.promanage.service.IFolderShareService;
import com.promanage.service.IPermissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FolderShareServiceImpl implements IFolderShareService {

    private final FolderShareMapper folderShareMapper;
    private final IPermissionService permissionService;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FolderShare createShare(final Long folderId, final Long sharedBy, final Long sharedWithUserId,
                                   final String permissionLevel, final String expiresAt) {
        log.info("创建文件夹分享, folderId={}, sharedBy={}, sharedWithUserId={}", folderId, sharedBy, sharedWithUserId);

        validatePermissionLevel(permissionLevel);

        final FolderShare share = new FolderShare();
        share.setFolderId(folderId);
        share.setSharedBy(sharedBy);
        share.setSharedWithUserId(sharedWithUserId);
        share.setPermissionLevel(permissionLevel);
        share.setExpiresAt(parseExpiresAt(expiresAt));
        share.setCreatedAt(LocalDateTime.now());
        folderShareMapper.insert(share);

        return share;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FolderShare createExternalShare(final Long folderId, final Long sharedBy,
                                           final String permissionLevel, final String expiresAt) {
        log.info("创建外部分享链接, folderId={}, sharedBy={}", folderId, sharedBy);

        validatePermissionLevel(permissionLevel);

        final FolderShare share = new FolderShare();
        share.setFolderId(folderId);
        share.setSharedBy(sharedBy);
        share.setShareToken(UUID.randomUUID().toString().replace("-", ""));
        share.setPermissionLevel(permissionLevel);
        share.setExpiresAt(parseExpiresAt(expiresAt));
        share.setCreatedAt(LocalDateTime.now());
        folderShareMapper.insert(share);

        return share;
    }

    @Override
    public List<FolderShare> getSharesByFolder(final Long folderId) {
        return folderShareMapper.findByFolderId(folderId);
    }

    @Override
    public List<FolderShare> getSharesByUser(final Long userId) {
        return folderShareMapper.findBySharedWithUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revokeShare(final Long folderId, final Long shareId) {
        log.info("撤销文件夹分享, folderId={}, shareId={}", folderId, shareId);
        final FolderShare share = folderShareMapper.selectById(shareId);
        if (share == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分享记录不存在");
        }
        if (!Objects.equals(folderId, share.getFolderId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该分享记录");
        }
        folderShareMapper.deleteById(shareId);
    }

    @Override
    public FolderShare validateShareAccess(final String shareToken) {
        final FolderShare share = folderShareMapper.findByShareToken(shareToken);
        if (share == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分享链接无效");
        }
        if (share.getExpiresAt() != null && share.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "分享链接已过期");
        }
        return share;
    }

    @Override
    public boolean hasFolderPermission(final Long userId, final Long folderId, final String requiredLevel) {
        final List<FolderShare> shares = folderShareMapper.findByFolderId(folderId);
        for (final FolderShare share : shares) {
            if (userId != null && userId.equals(share.getSharedWithUserId())) {
                if (share.getExpiresAt() != null && share.getExpiresAt().isBefore(LocalDateTime.now())) {
                    continue;
                }
                if (comparePermission(share.getPermissionLevel(), requiredLevel) >= 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private void validatePermissionLevel(final String level) {
        if (!"READ".equals(level) && !"WRITE".equals(level) && !"ADMIN".equals(level)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "权限级别必须为 READ, WRITE 或 ADMIN");
        }
    }

    private LocalDateTime parseExpiresAt(final String expiresAt) {
        if (expiresAt == null || expiresAt.isBlank()) {
            return null;
        }
        return LocalDateTime.parse(expiresAt, FMT);
    }

    private int comparePermission(final String actual, final String required) {
        return Integer.compare(permissionRank(actual), permissionRank(required));
    }

    private int permissionRank(final String level) {
        return switch (level) {
            case "ADMIN" -> 3;
            case "WRITE" -> 2;
            case "READ" -> 1;
            default -> 0;
        };
    }
}
