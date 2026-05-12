package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.Subscription;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订阅 Mapper 接口
 *
 * @author ProManage Team
 */
@Mapper
public interface SubscriptionMapper extends BaseMapper<Subscription> {
}
