package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.BugStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.tenant.TenantContext;
import com.promanage.service.IBugService;
import com.promanage.service.entity.Bug;
import com.promanage.service.entity.BugActivity;
import com.promanage.service.mapper.BugActivityMapper;
import com.promanage.service.mapper.BugMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 缺陷服务实现（B9：测试 FAIL 自动建 Bug + Bug CRUD）。
 *
 * <p>收口原先散落在 {@code BugController} 中的 Mapper 直接调用：写操作均由本类封装，
 * 并维护 {@link BugActivity} 事件日志；状态变更复用 {@link BugStatus#requireTransitionTo} 状态机。</p>
 *
 * <p>租户隔离：实体的 {@code organizationId} 从 {@link TenantContext} 解析，
 * 取不到时回退到默认组织 1L（与 {@code BugController.currentOrgId} 行为一致）。</p>
 *
 * @author ProManage Team
 * @since M1-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BugServiceImpl implements IBugService {

    private final BugMapper bugMapper;
    private final BugActivityMapper bugActivityMapper;

    @Override
    public Bug getBugById(final Long id) {
        if (id == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "缺陷ID不能为空");
        }
        return requireBug(id); // L2: 不存在抛 DATA_NOT_FOUND，与 requireBug 一致
    }

    @Override
    public PageResult<Bug> listBugs(final Long projectId, final Integer status, final Integer severity,
                                    final int page, final int pageSize) {
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        final LambdaQueryWrapper<Bug> wrapper = new LambdaQueryWrapper<Bug>()
                .eq(Bug::getProjectId, projectId)
                .eq(status != null, Bug::getStatus, status)
                .eq(severity != null, Bug::getSeverity, severity)
                .orderByDesc(Bug::getId);

        final IPage<Bug> pageParam = new Page<>(page, pageSize);
        final IPage<Bug> result = bugMapper.selectPage(pageParam, wrapper);
        return PageResult.of(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Bug createBug(final Bug bug, final Long creatorId) {
        if (bug == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "缺陷信息不能为空");
        }
        if (bug.getProjectId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        if (bug.getStatus() == null) {
            bug.setStatus(BugStatus.OPEN.getCode());
        }
        if (bug.getSeverity() == null) {
            bug.setSeverity(3); // MAJOR 默认
        }
        if (bug.getPriority() == null) {
            bug.setPriority(2); // MEDIUM 默认
        }
        if (bug.getReporterId() == null) {
            bug.setReporterId(creatorId);
        }
        if (bug.getAssigneeId() == null) {
            bug.setAssigneeId(creatorId);
        }
        bug.setOrganizationId(currentOrgId());
        bug.setCreatorId(creatorId);
        bug.setUpdaterId(creatorId);

        bugMapper.insert(bug);

        // 记录初始状态变更（OPEN）
        final BugStatus created = BugStatus.fromCode(bug.getStatus());
        if (created != null) {
            recordBugActivity(bug.getId(), "STATUS_CHANGE", null,
                    created.getApiValue(), "创建缺陷", creatorId);
        }
        return bug;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Bug updateBug(final Long id, final Bug update, final Long operatorId) {
        if (update == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "缺陷更新内容不能为空");
        }
        final Bug bug = requireBug(id);
        // 仅合并非空字段（状态变更请走 updateBugStatus）
        if (update.getTitle() != null) {
            bug.setTitle(update.getTitle());
        }
        if (update.getDescription() != null) {
            bug.setDescription(update.getDescription());
        }
        if (update.getStepsToReproduce() != null) {
            bug.setStepsToReproduce(update.getStepsToReproduce());
        }
        if (update.getExpectedResult() != null) {
            bug.setExpectedResult(update.getExpectedResult());
        }
        if (update.getActualResult() != null) {
            bug.setActualResult(update.getActualResult());
        }
        if (update.getSeverity() != null) {
            bug.setSeverity(update.getSeverity());
        }
        if (update.getPriority() != null) {
            bug.setPriority(update.getPriority());
        }
        if (update.getAssigneeId() != null) {
            bug.setAssigneeId(update.getAssigneeId());
        }
        bug.setUpdaterId(operatorId);

        bugMapper.updateById(bug);
        return bug;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBug(final Long id, final Long operatorId) {
        requireBug(id);
        // 逻辑删除（BaseEntity 带 @TableLogic）
        final Bug patch = new Bug();
        patch.setId(id);
        patch.setDeleted(true);
        patch.setDeletedBy(operatorId);
        patch.setUpdaterId(operatorId);
        bugMapper.updateById(patch);
        log.info("缺陷已逻辑删除: id={}, operator={}", id, operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Bug updateBugStatus(final Long id, final Integer newStatus, final Long operatorId) {
        final Bug bug = requireBug(id);
        final BugStatus current = BugStatus.fromCode(bug.getStatus());
        if (current == null) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "当前缺陷状态异常: " + bug.getStatus());
        }
        final BugStatus target = BugStatus.fromCode(newStatus);
        if (target == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "未知缺陷状态码: " + newStatus);
        }
        // 状态机校验：非法转移抛 BusinessException
        current.requireTransitionTo(target);

        bug.setStatus(target.getCode());
        bug.setUpdaterId(operatorId);
        bugMapper.updateById(bug);

        // 记录状态变更历史
        recordBugActivity(bug.getId(), "STATUS_CHANGE", current.getApiValue(),
                target.getApiValue(), "修改状态", operatorId);
        return bug;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createBugFromTestFailure(final Long testCaseId, final Long testExecutionId,
                                         final String failureReason, final Long creatorId, final Long projectId) {
        log.info("B9: 测试 FAIL 自动创建 Bug, testCaseId={}, executionId={}, projectId={}",
                testCaseId, testExecutionId, projectId);

        final Bug bug = new Bug();
        bug.setProjectId(projectId);
        bug.setTitle("【测试失败】测试用例 #" + testCaseId + " 执行失败");
        String desc = "测试用例执行失败，自动创建缺陷。";
        if (failureReason != null && !failureReason.isBlank()) {
            desc += "\n失败原因：" + failureReason;
        }
        bug.setDescription(desc);
        // 测试失败产生的缺陷：默认 严重度=高(3)、优先级=高(3)
        bug.setSeverity(3);
        bug.setPriority(3);
        bug.setStatus(BugStatus.OPEN.getCode());
        bug.setTestCaseId(testCaseId);
        bug.setTestExecutionId(testExecutionId);
        bug.setReporterId(creatorId);
        bug.setAssigneeId(creatorId);
        bug.setOrganizationId(currentOrgId());
        bug.setCreatorId(creatorId);
        bug.setUpdaterId(creatorId);

        bugMapper.insert(bug);

        recordBugActivity(bug.getId(), "STATUS_CHANGE", null,
                BugStatus.OPEN.getApiValue(), "测试执行失败自动创建", creatorId);
        log.info("B9: Bug 已创建, bugId={}, testCaseId={}", bug.getId(), testCaseId);
    }

    // ===== 私有辅助 =====

    private Bug requireBug(final Long id) {
        final Bug bug = bugMapper.selectById(id);
        if (bug == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "缺陷不存在");
        }
        return bug;
    }

    /**
     * 记录缺陷活动并返回创建的活动实体。
     */
    private BugActivity recordBugActivity(final Long bugId, final String action, final String fromValue,
                                   final String toValue, final String comment, final Long actorId) {
        final BugActivity activity = new BugActivity();
        activity.setBugId(bugId);
        activity.setAction(action);
        activity.setFromValue(fromValue);
        activity.setToValue(toValue);
        activity.setComment(comment);
        activity.setActorId(actorId);
        activity.setOrganizationId(currentOrgId());
        activity.setCreatedAt(LocalDateTime.now());
        bugActivityMapper.insert(activity);
        return activity;
    }

    /**
     * 解析当前租户（组织）ID。取不到时回退到默认组织 1L。
     */
    private Long currentOrgId() {
        final Long tid = TenantContext.getTenantId();
        return tid != null ? tid : 1L;
    }

    // ===== M3: 列表查询/批量删除/评论/活动 =====

    @Override
    public PageResult<Bug> listBugsFiltered(final Long projectId, final String keyword,
                                            final Long assigneeId, final Integer status, final Integer severity,
                                            final Integer priority, final int page, final int pageSize) {
        final LambdaQueryWrapper<Bug> wrapper = new LambdaQueryWrapper<Bug>()
                .eq(projectId != null, Bug::getProjectId, projectId)
                .eq(status != null, Bug::getStatus, status)
                .eq(severity != null, Bug::getSeverity, severity)
                .eq(priority != null, Bug::getPriority, priority)
                .eq(assigneeId != null, Bug::getAssigneeId, assigneeId);
        if (keyword != null && !keyword.isBlank()) {
            final String kw = keyword;
            wrapper.and(w -> w.like(Bug::getTitle, kw).or().like(Bug::getDescription, kw));
        }
        wrapper.orderByDesc(Bug::getId);

        final IPage<Bug> pageParam = new Page<>(page, pageSize);
        final IPage<Bug> result = bugMapper.selectPage(pageParam, wrapper);
        return PageResult.of(result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteBugs(final List<Long> ids, final Long operatorId) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (final Long id : ids) {
            deleteBug(id, operatorId); // 复用：校验存在 + 逻辑删除
        }
    }

    @Override
    public List<BugActivity> listBugComments(final Long bugId) {
        return bugActivityMapper.selectList(
                new LambdaQueryWrapper<BugActivity>()
                        .eq(BugActivity::getBugId, bugId)
                        .eq(BugActivity::getAction, "COMMENT")
                        .orderByAsc(BugActivity::getCreatedAt));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BugActivity addBugComment(final Long bugId, final String content, final Long authorId) {
        return recordBugActivity(bugId, "COMMENT", null, null, content, authorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBugComment(final Long commentId) {
        bugActivityMapper.deleteById(commentId);
    }

    @Override
    public List<BugActivity> listBugActivities(final Long bugId) {
        return bugActivityMapper.selectList(
                new LambdaQueryWrapper<BugActivity>()
                        .eq(BugActivity::getBugId, bugId)
                        .orderByAsc(BugActivity::getCreatedAt));
    }
}
