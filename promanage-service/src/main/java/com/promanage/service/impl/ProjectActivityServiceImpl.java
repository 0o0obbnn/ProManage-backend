package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.promanage.common.result.PageResult;
import com.promanage.service.IProjectActivityService;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.mapper.ProjectActivityMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 项目动态服务实现类。
 * <p>
 * 负责记录项目内操作动态，并提供按项目维度分页查询能力，
 * 用于项目时间线、审计回溯和协作可视化展示。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class ProjectActivityServiceImpl extends ServiceImpl<ProjectActivityMapper, ProjectActivity> implements IProjectActivityService {

    private final ProjectActivityMapper projectActivityMapper;

    @Override
    public void recordActivity(final Long projectId, final Long userId, final String activityType, final String content) {
        final ProjectActivity activity = new ProjectActivity();
        activity.setProjectId(projectId);
        activity.setUserId(userId);
        activity.setActivityType(activityType);
        activity.setContent(content);
        projectActivityMapper.insert(activity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ProjectActivity> getProjectActivities(final Long projectId, final Integer page, final Integer pageSize) {
        final Page<ProjectActivity> pageRequest = new Page<>(page, pageSize);
        final LambdaQueryWrapper<ProjectActivity> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ProjectActivity::getProjectId, projectId)
                .orderByDesc(ProjectActivity::getCreateTime);
        final Page<ProjectActivity> pageResult = projectActivityMapper.selectPage(pageRequest, queryWrapper);
        return PageResult.of(pageResult.getRecords(), pageResult.getTotal(), (int)pageResult.getCurrent(), (int)pageResult.getSize());
    }
}
