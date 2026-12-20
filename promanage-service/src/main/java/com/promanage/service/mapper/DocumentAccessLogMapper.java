package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.DocumentAccessLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文档访问日志 Mapper 接口
 * <p>
 * 提供文档访问日志的数据访问方法
 * </p>
 *
 * @author ProManage Team
 * @since 1.0.9
 */
@Mapper
public interface DocumentAccessLogMapper extends BaseMapper<DocumentAccessLog> {

    /**
     * 查询用户最近访问的文档ID列表（按最近访问时间倒序，去重）
     *
     * @param userId 用户ID
     * @param limit  返回数量上限
     * @return 文档ID列表
     */
    List<Long> findRecentAccessedDocumentIds(@Param("userId") Long userId, @Param("limit") int limit);
}
