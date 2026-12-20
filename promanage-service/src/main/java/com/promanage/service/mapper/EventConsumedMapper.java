package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.EventConsumed;
import org.apache.ibatis.annotations.Mapper;

/**
 * 事件消费幂等记录 Mapper（ADR0005）
 */
@Mapper
public interface EventConsumedMapper extends BaseMapper<EventConsumed> {
}
