package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.ContentFollow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 内容关注 Mapper 接口
 * <p>
 * 处理用户对项目/文档的显式关注数据访问
 * </p>
 *
 * @author ProManage Team
 */
@Mapper
public interface ContentFollowMapper extends BaseMapper<ContentFollow> {

    /**
     * 查询用户关注的指定类型的目标ID列表
     *
     * @param userId     用户ID
     * @param targetType 目标类型 (PROJECT / DOCUMENT)
     * @return 目标ID列表
     */
    @Select("SELECT target_id FROM tb_content_follow " +
            "WHERE user_id = #{userId} AND target_type = #{targetType} AND deleted = false " +
            "ORDER BY create_time DESC")
    List<Long> findTargetIdsByUserIdAndType(@Param("userId") Long userId,
                                            @Param("targetType") String targetType);

    /**
     * 查询用户的所有关注记录
     *
     * @param userId 用户ID
     * @return 关注记录列表
     */
    @Select("SELECT * FROM tb_content_follow " +
            "WHERE user_id = #{userId} AND deleted = false " +
            "ORDER BY create_time DESC")
    List<ContentFollow> findByUserId(@Param("userId") Long userId);

    /**
     * 统计用户关注的指定类型目标数量
     *
     * @param userId     用户ID
     * @param targetType 目标类型
     * @return 关注数量
     */
    @Select("SELECT COUNT(1) FROM tb_content_follow " +
            "WHERE user_id = #{userId} AND target_type = #{targetType} AND deleted = false")
    int countByUserIdAndType(@Param("userId") Long userId,
                             @Param("targetType") String targetType);

    /**
     * 检查用户是否已关注指定目标
     *
     * @param userId     用户ID
     * @param targetType 目标类型
     * @param targetId   目标ID
     * @return 关注记录数量
     */
    @Select("SELECT COUNT(1) FROM tb_content_follow " +
            "WHERE user_id = #{userId} AND target_type = #{targetType} AND target_id = #{targetId} AND deleted = false")
    int countByUserAndTarget(@Param("userId") Long userId,
                             @Param("targetType") String targetType,
                             @Param("targetId") Long targetId);
}
