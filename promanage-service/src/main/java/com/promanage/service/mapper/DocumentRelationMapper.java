package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.DocumentRelation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 文档关联关系Mapper接口
 * <p>
 * 处理文档之间的显式关联关系数据访问
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-12
 */
@Mapper
public interface DocumentRelationMapper extends BaseMapper<DocumentRelation> {

    /**
     * 查询与指定文档相关的所有关联关系（作为源或目标）
     *
     * @param documentId 文档ID
     * @return 关联关系列表
     */
    @Select("SELECT * FROM tb_document_relation " +
            "WHERE deleted = FALSE " +
            "AND (source_doc_id = #{documentId} OR target_id = #{documentId}) " +
            "ORDER BY created_at DESC")
    List<DocumentRelation> findByDocumentId(@Param("documentId") Long documentId);

    /**
     * 查询从指定文档出发的关联关系（作为源文档）
     *
     * @param documentId 源文档ID
     * @return 关联关系列表
     */
    @Select("SELECT * FROM tb_document_relation " +
            "WHERE deleted = FALSE " +
            "AND source_doc_id = #{documentId} " +
            "ORDER BY created_at DESC")
    List<DocumentRelation> findBySourceDocumentId(@Param("documentId") Long documentId);

    /**
     * 检查两个文档之间是否已存在指定类型的关联关系
     *
     * @param sourceDocumentId 源文档ID
     * @param targetDocumentId 目标文档ID
     * @param relationType     关联类型
     * @return 是否存在
     */
    @Select("SELECT COUNT(*) > 0 FROM tb_document_relation " +
            "WHERE deleted = FALSE " +
            "AND source_doc_id = #{sourceDocumentId} " +
            "AND target_id = #{targetDocumentId} " +
            "AND target_type = 'DOCUMENT' " +
            "AND relation_type = #{relationType}")
    boolean existsRelation(@Param("sourceDocumentId") Long sourceDocumentId,
                           @Param("targetDocumentId") Long targetDocumentId,
                           @Param("relationType") String relationType);

    /**
     * 逻辑删除两个文档之间的指定关联关系
     *
     * @param sourceDocumentId 源文档ID
     * @param targetDocumentId 目标文档ID
     * @param relationType     关联类型
     * @param deletedBy        删除人ID
     * @return 影响行数
     */
    @Update("UPDATE tb_document_relation SET deleted = TRUE, deleted_by = #{deletedBy}, " +
            "updated_at = CURRENT_TIMESTAMP " +
            "WHERE deleted = FALSE " +
            "AND source_doc_id = #{sourceDocumentId} " +
            "AND target_id = #{targetDocumentId} " +
            "AND target_type = 'DOCUMENT' " +
            "AND relation_type = #{relationType}")
    int softDeleteRelation(@Param("sourceDocumentId") Long sourceDocumentId,
                           @Param("targetDocumentId") Long targetDocumentId,
                           @Param("relationType") String relationType,
                           @Param("deletedBy") Long deletedBy);

    /**
     * 逻辑删除指定文档的所有关联关系
     *
     * @param documentId 文档ID
     * @param deletedBy  删除人ID
     * @return 影响行数
     */
    @Update("UPDATE tb_document_relation SET deleted = TRUE, deleted_by = #{deletedBy}, " +
            "updated_at = CURRENT_TIMESTAMP " +
            "WHERE deleted = FALSE " +
            "AND (source_doc_id = #{documentId} OR target_id = #{documentId})")
    int softDeleteAllByDocumentId(@Param("documentId") Long documentId,
                                  @Param("deletedBy") Long deletedBy);
}
