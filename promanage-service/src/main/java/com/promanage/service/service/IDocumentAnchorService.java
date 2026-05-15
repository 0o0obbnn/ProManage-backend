package com.promanage.service.service;

import com.promanage.service.entity.DocumentAnchor;

import java.util.List;

/**
 * 文档锚点服务接口
 * <p>
 * 提供文档锚点的查询和生成功能
 * </p>
 *
 * @author ProManage Team
 * @since 1.0.13
 */
public interface IDocumentAnchorService {

    /**
     * 获取指定文档的所有锚点
     *
     * @param documentId 文档ID
     * @return 锚点列表（按行号升序）
     */
    List<DocumentAnchor> listAnchors(Long documentId);

    /**
     * 获取指定文档的指定锚点
     *
     * @param documentId 文档ID
     * @param anchorKey  锚点键
     * @return 锚点实体，不存在时返回null
     */
    DocumentAnchor getAnchor(Long documentId, String anchorKey);

    /**
     * 从文档内容中解析并生成锚点，持久化到数据库
     * <p>
     * 支持markdown和html内容类型。会先清除该文档的旧锚点再重新生成。
     * </p>
     *
     * @param documentId 文档ID
     * @param content    文档内容
     * @param contentType 内容类型（markdown/html）
     */
    void generateAndSave(Long documentId, String content, String contentType);
}
