package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.EventOutbox;
import org.apache.ibatis.annotations.Mapper;

/**
 * 事件 Outbox Mapper（ADR0005）
 */
@Mapper
public interface EventOutboxMapper extends BaseMapper<EventOutbox> {
}
