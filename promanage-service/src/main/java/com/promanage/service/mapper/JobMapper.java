package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.Job;
import org.apache.ibatis.annotations.Mapper;

/**
 * 异步作业 Mapper（ADR0006）
 */
@Mapper
public interface JobMapper extends BaseMapper<Job> {
}
