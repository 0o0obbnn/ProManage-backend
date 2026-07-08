package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.LlmCallLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * LLM调用日志Mapper接口
 */
@Mapper
public interface LlmCallLogMapper extends BaseMapper<LlmCallLog> {
}
