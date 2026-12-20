package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.UserEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 用户行为埋点 Mapper
 */
@Mapper
public interface UserEventMapper extends BaseMapper<UserEvent> {

    @Select("SELECT COUNT(DISTINCT user_id) FROM tb_user_event WHERE occurred_at >= #{since} AND organization_id = #{orgId}")
    int countActiveUsers(@Param("since") LocalDateTime since, @Param("orgId") Long orgId);

    @Select("SELECT COUNT(DISTINCT team_id) FROM tb_user_event WHERE occurred_at >= #{since} AND organization_id = #{orgId} AND team_id IS NOT NULL")
    int countActiveTeams(@Param("since") LocalDateTime since, @Param("orgId") Long orgId);
}
