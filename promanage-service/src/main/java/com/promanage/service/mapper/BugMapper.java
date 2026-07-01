package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.Bug;
import org.apache.ibatis.annotations.Mapper;

/** 缺陷 Mapper（M1-08） */
@Mapper
public interface BugMapper extends BaseMapper<Bug> {
}
