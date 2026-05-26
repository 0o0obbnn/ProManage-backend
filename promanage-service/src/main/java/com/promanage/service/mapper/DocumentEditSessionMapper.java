package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.DocumentEditSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文档编辑会话Mapper接口
 * <p>
 * 提供编辑会话数据访问方法，支持会话的查询、创建、更新和删除
 * </p>
 */
@Mapper
public interface DocumentEditSessionMapper extends BaseMapper<DocumentEditSession> {

    /**
     * 根据会话ID查询编辑会话
     *
     * @param sessionId 会话唯一标识符
     * @return 编辑会话实体
     */
    DocumentEditSession findBySessionId(@Param("sessionId") String sessionId);

    /**
     * 根据文档ID查询所有活跃的编辑会话
     *
     * @param documentId 文档ID
     * @return 活跃编辑会话列表
     */
    List<DocumentEditSession> findActiveByDocumentId(@Param("documentId") Long documentId);

    /**
     * 根据会话ID删除编辑会话
     *
     * @param sessionId 会话唯一标识符
     * @return 删除的记录数
     */
    int deleteBySessionId(@Param("sessionId") String sessionId);
}
