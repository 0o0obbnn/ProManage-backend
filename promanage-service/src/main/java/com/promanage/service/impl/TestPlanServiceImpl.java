package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.ITestPlanService;
import com.promanage.service.entity.TestPlan;
import com.promanage.service.mapper.TestPlanMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 测试计划服务实现（承重墙 §2.2 分层收口）。
 *
 * <p>收口原先散落在 {@code TestPlanController} 中的 Mapper 直接调用：
 * 查询/创建/更新/删除均由本类统一封装，写操作加事务，
 * “不存在”统一抛 {@link BusinessException}（“测试计划不存在”）。</p>
 *
 * <p>继承 {@link ServiceImpl} 以复用 MyBatis-Plus 的 {@code IService} 能力；
 * 本实现内部仍显式调用 {@link TestPlanMapper}，与现有 {@code BugServiceImpl} 的风格保持一致。</p>
 *
 * @author ProManage Team
 * @since M1-07
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TestPlanServiceImpl extends ServiceImpl<TestPlanMapper, TestPlan> implements ITestPlanService {

    private final TestPlanMapper testPlanMapper;

    @Override
    public List<TestPlan> listByProjectId(final Long projectId) {
        return testPlanMapper.selectList(
                new LambdaQueryWrapper<TestPlan>().eq(TestPlan::getProjectId, projectId));
    }

    @Override
    public TestPlan getByIdOrThrow(final Long id) {
        final TestPlan plan = testPlanMapper.selectById(id);
        if (plan == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "测试计划不存在");
        }
        return plan;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TestPlan createPlan(final TestPlan plan) {
        testPlanMapper.insert(plan);
        return plan;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TestPlan updatePlan(final TestPlan plan) {
        testPlanMapper.updateById(plan);
        return plan;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePlanById(final Long id) {
        testPlanMapper.deleteById(id);
    }
}
