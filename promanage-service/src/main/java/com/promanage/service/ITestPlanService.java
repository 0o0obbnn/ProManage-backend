package com.promanage.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.promanage.service.entity.TestPlan;

import java.util.List;

/**
 * 测试计划服务接口（M1-07 / 承重墙 §2.2 分层收口）。
 *
 * <p>原先 {@code TestPlanController} 直接注入并调用 {@code TestPlanMapper}，
 * 违反“Controller 不得直接访问 Mapper”的分层规则。所有测试计划的持久化操作
 * 收口到本服务，Controller 仅依赖 {@link ITestPlanService}。</p>
 *
 * @author ProManage Team
 * @since M1-07
 */
public interface ITestPlanService extends IService<TestPlan> {

    /**
     * 按项目ID查询测试计划列表。
     *
     * @param projectId 项目ID
     * @return 该项目下的全部测试计划
     */
    List<TestPlan> listByProjectId(Long projectId);

    /**
     * 根据 ID 查询测试计划，不存在时抛 {@link com.promanage.common.exception.BusinessException}。
     *
     * @param id 测试计划ID
     * @return 测试计划实体
     */
    TestPlan getByIdOrThrow(Long id);

    /**
     * 创建测试计划。
     *
     * @param plan 已填充字段的测试计划实体
     * @return 已持久化的测试计划（含生成的 id）
     */
    TestPlan createPlan(TestPlan plan);

    /**
     * 更新测试计划。
     *
     * @param plan 待更新的测试计划实体（需含 id）
     * @return 更新后的测试计划
     */
    TestPlan updatePlan(TestPlan plan);

    /**
     * 根据 ID 删除测试计划。
     *
     * @param id 测试计划ID
     */
    void deletePlanById(Long id);
}
