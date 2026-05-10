package com.promanage.service.service;

import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;

import java.util.List;

/**
 * 文档版本服务接口
 * <p>
 * 提供文档版本管理的业务逻辑,包括版本查询、版本创建和回滚
 * </p>
 *
 * @author ProManage Team
 * @date 2026-05-09
 */
public interface IDocumentVersionService {

    /**
     * 查询文档的所有版本
     *
     * @param documentId 文档ID
     * @param userId     用户ID
     * @return 版本列表
     */
    List<DocumentVersion> listVersions(Long documentId, Long userId);

    /**
     * 根据版本号查询文档版本
     *
     * @param documentId 文档ID
     * @param version    版本号
     * @param userId     用户ID
     * @return 文档版本实体
     */
    DocumentVersion getVersion(Long documentId, String version, Long userId);

    /**
     * 创建文档版本
     *
     * @param documentVersion 文档版本实体
     * @param creatorId       创建人ID
     * @return 版本ID
     */
    Long createVersion(DocumentVersion documentVersion, Long creatorId);

    /**
     * 回滚到指定版本
     * <p>
     * 将指定版本的内容恢复为当前版本
     * </p>
     *
     * @param documentId 文档ID
     * @param version    版本号
     * @param updaterId  更新人ID
     */
    Document rollbackToVersion(Long documentId, String version, Long updaterId);
}