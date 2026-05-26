package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.UserEvent;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户行为埋点 Mapper
 */
@Mapper
public interface UserEventMapper extends BaseMapper<UserEvent> {
}
