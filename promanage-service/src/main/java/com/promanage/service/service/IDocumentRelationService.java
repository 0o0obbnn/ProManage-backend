package com.promanage.service.service;

import com.promanage.service.dto.response.RelatedDocumentDTO;
import com.promanage.service.entity.DocumentRelation;

import java.util.List;

public interface IDocumentRelationService {
    /**
     * 根据共享标签获取相关文档（简单策略）
     */
    List<RelatedDocumentDTO> findRelatedByTags(Long documentId, int limit);

    /**
     * 创建文档关联关系
     *
     * @param sourceDocumentId 源文档ID
     * @param targetDocumentId 目标文档ID
     * @param relationType     关联类型 (REFERENCES, DEPENDS_ON, RELATED_TO)
     * @param description      关系描述
     * @param creatorId        创建人ID
     * @return 持久化后的关联关系实体
     * @throws IllegalArgumentException 如果参数无效
     * @throws IllegalStateException    如果关联关系已存在
     */
    DocumentRelation createRelation(Long sourceDocumentId, Long targetDocumentId,
                                    String relationType, String description, Long creatorId);

    /**
     * 获取文档的所有显式关联关系（作为源或目标）
     *
     * @param documentId 文档ID
     * @return 关联关系列表
     */
    List<DocumentRelation> findRelationsByDocumentId(Long documentId);

    /**
     * 删除文档关联关系
     *
     * @param sourceDocumentId 源文档ID
     * @param targetDocumentId 目标文档ID
     * @param relationType     关联类型
     * @param deletedBy        删除人ID
     * @return 是否删除成功
     */
    boolean deleteRelation(Long sourceDocumentId, Long targetDocumentId,
                           String relationType, Long deletedBy);
}
