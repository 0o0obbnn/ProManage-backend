package com.promanage.service.service;

import com.promanage.service.entity.Document;

import java.util.List;

/**
 * 文档访问日志服务接口
 * <p>
 * 负责记录用户对文档的访问行为，并提供基于访问历史的最近文档查询。
 * </p>
 *
 * @author ProManage Team
 * @since 1.0.9
 */
public interface IDocumentAccessLogService {

    /**
     * 记录一次文档访问事件。
     *
     * @param userId     访问用户ID
     * @param documentId 文档ID
     * @param accessType 访问类型: VIEW, EDIT, DOWNLOAD
     */
    void recordAccess(Long userId, Long documentId, String accessType);

    /**
     * 获取用户最近访问的文档列表（按最近访问时间倒序，去重）。
     * <p>
     * 返回的文档列表不包含已删除的文档。
     * </p>
     *
     * @param userId 用户ID
     * @param limit  返回数量上限
     * @return 文档列表
     */
    List<Document> getRecentAccessedDocuments(Long userId, int limit);
}
