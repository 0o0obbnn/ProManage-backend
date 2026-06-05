package com.promanage.service;

import com.promanage.service.entity.FolderShare;

import java.util.List;

public interface IFolderShareService {

    FolderShare createShare(Long folderId, Long sharedBy, Long sharedWithUserId,
                            String permissionLevel, String expiresAt);

    FolderShare createExternalShare(Long folderId, Long sharedBy,
                                    String permissionLevel, String expiresAt);

    List<FolderShare> getSharesByFolder(Long folderId);

    List<FolderShare> getSharesByUser(Long userId);

    void revokeShare(Long folderId, Long shareId);

    FolderShare validateShareAccess(String shareToken);

    boolean hasFolderPermission(Long userId, Long folderId, String requiredLevel);
}
