package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.TaskDependency;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 任务依赖关系Mapper接口
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-03
 */
@Mapper
public interface TaskDependencyMapper extends BaseMapper<TaskDependency> {

    /**
     * 查询任务的所有前置任务ID列表
     *
     * @param taskId 任务ID
     * @return 前置任务ID列表
     */
    @Select("SELECT depends_on_task_id FROM tb_task_dependency WHERE task_id = #{taskId}")
    List<Long> findPrerequisiteTaskIds(@Param("taskId") Long taskId);

    /**
     * 查询任务的所有依赖任务ID列表（依赖当前任务的任务）
     *
     * @param taskId 任务ID
     * @return 依赖任务ID列表
     */
    @Select("SELECT task_id FROM tb_task_dependency WHERE depends_on_task_id = #{taskId}")
    List<Long> findDependentTaskIds(@Param("taskId") Long taskId);

    /**
     * 检查两个任务之间是否存在依赖关系
     *
     * @param prerequisiteTaskId 前置任务ID
     * @param dependentTaskId 依赖任务ID
     * @return true表示存在依赖关系
     */
    @Select("SELECT COUNT(*) > 0 FROM tb_task_dependency WHERE task_id = #{dependentTaskId} AND depends_on_task_id = #{prerequisiteTaskId}")
    boolean existsDependency(@Param("prerequisiteTaskId") Long prerequisiteTaskId,
                            @Param("dependentTaskId") Long dependentTaskId);

    /**
     * 删除任务依赖关系
     *
     * @param prerequisiteTaskId 前置任务ID
     * @param dependentTaskId 依赖任务ID
     * @return 删除的记录数
     */
    @Delete("DELETE FROM tb_task_dependency WHERE task_id = #{dependentTaskId} AND depends_on_task_id = #{prerequisiteTaskId}")
    int deleteDependency(@Param("prerequisiteTaskId") Long prerequisiteTaskId,
                        @Param("dependentTaskId") Long dependentTaskId);

    /**
     * 删除任务的所有依赖关系（作为前置任务或依赖任务）
     *
     * @param taskId 任务ID
     * @return 删除的记录数
     */
    @Delete("DELETE FROM tb_task_dependency WHERE task_id = #{taskId} OR depends_on_task_id = #{taskId}")
    int deleteAllDependenciesByTaskId(@Param("taskId") Long taskId);
}

