package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.DocumentAnchor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 文档锚点Mapper接口
 *
 * @author ProManage Team
 * @since 1.0.13
 */
@Mapper
public interface DocumentAnchorMapper extends BaseMapper<DocumentAnchor> {

    /**
     * 查询指定文档的所有未删除锚点
     *
     * @param documentId 文档ID
     * @return 锚点列表
     */
    @Select("SELECT * FROM tb_document_anchor " +
            "WHERE deleted = FALSE " +
            "AND document_id = #{documentId} " +
            "ORDER BY line_number ASC")
    List<DocumentAnchor> findByDocumentId(@Param("documentId") Long documentId);

    /**
     * 查询指定文档的指定锚点键
     *
     * @param documentId 文档ID
     * @param anchorKey  锚点键
     * @return 锚点实体，可能为null
     */
    @Select("SELECT * FROM tb_document_anchor " +
            "WHERE deleted = FALSE " +
            "AND document_id = #{documentId} " +
            "AND anchor_key = #{anchorKey}")
    DocumentAnchor findByDocumentIdAndAnchorKey(@Param("documentId") Long documentId,
                                                 @Param("anchorKey") String anchorKey);
}
