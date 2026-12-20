package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.dto.SearchResultDTO;
import com.promanage.service.entity.Task;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 任务Mapper接口
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-03
 */
@Mapper
public interface TaskMapper extends BaseMapper<Task> {

    /**
     * 搜索任务（用于搜索服务）
     *
     * @param keyword 关键词
     * @param projectId 项目ID（可选）
     * @param offset 偏移量
     * @param limit 限制数量
     * @param organizationId 组织ID（SP-2 S1 租户隔离必传）
     * @return 任务搜索结果列表
     */
    List<SearchResultDTO> searchTasks(@Param("keyword") String keyword,
                                     @Param("projectId") Long projectId,
                                     @Param("offset") Integer offset,
                                     @Param("limit") Integer limit,
                                     @Param("organizationId") Long organizationId);

    /**
     * 统计搜索任务数量
     *
     * @param keyword 关键词
     * @param projectId 项目ID（可选）
     * @param organizationId 组织ID（SP-2 S1 租户隔离必传）
     * @return 任务数量
     */
    Long countSearchTasks(@Param("keyword") String keyword,
                          @Param("projectId") Long projectId,
                          @Param("organizationId") Long organizationId);

    /**
     * 根据关键词获取不重复的任务标题（用于搜索建议）
     *
     * @param keyword 关键词
     * @return 任务标题列表
     */
    List<String> getDistinctTitlesByKeyword(@Param("keyword") String keyword, @Param("organizationId") Long organizationId);
}