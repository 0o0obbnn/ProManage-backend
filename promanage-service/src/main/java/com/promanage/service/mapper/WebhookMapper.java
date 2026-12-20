package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.Webhook;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface WebhookMapper extends BaseMapper<Webhook> {
}
