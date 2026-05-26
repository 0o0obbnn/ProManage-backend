package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.DocumentUploadSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 文档上传会话Mapper接口
 * <p>
 * 提供上传会话数据访问方法，支持会话的查询、创建、更新和删除
 * </p>
 */
@Mapper
public interface DocumentUploadSessionMapper extends BaseMapper<DocumentUploadSession> {

    /**
     * 根据会话ID查询上传会话
     *
     * @param sessionId 会话唯一标识符
     * @return 上传会话实体
     */
    DocumentUploadSession findBySessionId(@Param("sessionId") String sessionId);

    /**
     * 根据会话ID删除上传会话
     *
     * @param sessionId 会话唯一标识符
     * @return 删除的记录数
     */
    int deleteBySessionId(@Param("sessionId") String sessionId);
}
