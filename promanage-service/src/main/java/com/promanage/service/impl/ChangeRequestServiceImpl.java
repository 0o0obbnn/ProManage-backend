package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.domain.BatchOperationResult;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.common.enums.Priority;
import com.promanage.common.event.ChangeApprovedEvent;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.event.DomainEventPublisher;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestApproval;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.Project;
import com.promanage.service.dto.ChangeRequestTimelineResponse;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.ChangeRequestApprovalMapper;
import com.promanage.service.mapper.ChangeRequestImpactMapper;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.IChangeRequestService;
import com.promanage.service.IProjectService;
import com.promanage.service.IPermissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChangeRequestServiceImpl implements IChangeRequestService {

    private final ChangeRequestMapper changeRequestMapper;
    private final ChangeRequestImpactMapper changeRequestImpactMapper;
    private final ChangeRequestApprovalMapper changeRequestApprovalMapper;
    private final CommentMapper commentMapper;
    private final IProjectService projectService;
    private final IPermissionService permissionService;
    private final ChangeRequestImpactAnalyzer changeRequestImpactAnalyzer;
    private final ChangeRequestTimelineBuilder changeRequestTimelineBuilder;
    private final DomainEventPublisher domainEventPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createChangeRequest(final ChangeRequest changeRequest) {
        log.info("创建变更请求, title={}, projectId={}",
                changeRequest != null ? changeRequest.getTitle() : null,
                changeRequest != null ? changeRequest.getProjectId() : null);

        if (changeRequest == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求信息不能为空");
        }
        if (changeRequest.getTitle() == null || changeRequest.getTitle().isBlank()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求标题不能为空");
        }
        if (changeRequest.getProjectId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "未登录"));

        if (!permissionService.isProjectMember(currentUserId, changeRequest.getProjectId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您不是该项目成员，无权创建变更请求");
        }

        if (changeRequest.getStatus() == null) {
            changeRequest.setStatus(ChangeRequestStatus.DRAFT.getCode());
        }
        if (changeRequest.getPriority() == null) {
            changeRequest.setPriority(Priority.MEDIUM.getValue());
        }

        changeRequest.setRequesterId(currentUserId);
        changeRequest.setCreatorId(currentUserId);
        changeRequest.setUpdaterId(currentUserId);

        final int result = changeRequestMapper.insert(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "创建变更请求失败");
        }

        log.info("变更请求创建成功, id={}, title={}", changeRequest.getId(), changeRequest.getTitle());
        return changeRequest.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateChangeRequest(final ChangeRequest changeRequest) {
        log.info("更新变更请求, id={}, title={}", changeRequest.getId(), changeRequest.getTitle());

        if (changeRequest.getId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "未登录"));

        if (!permissionService.canAccessChangeRequest(currentUserId, changeRequest.getId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权修改此变更请求");
        }

        final ChangeRequest existing = getChangeRequestByIdWithoutPermissionCheck(changeRequest.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        final ChangeRequestStatus currentStatus = ChangeRequestStatus.fromCode(existing.getStatus());
        if (currentStatus == null || !currentStatus.isEditable()) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有草稿状态的变更请求可以更新");
        }

        changeRequest.setUpdaterId(currentUserId);

        final int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "更新变更请求失败");
        }

        log.info("变更请求更新成功, id={}", changeRequest.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChangeRequest(final Long changeRequestId, final Long userId) {
        log.info("删除变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        if (!permissionService.canAccessChangeRequest(userId, changeRequestId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权删除此变更请求");
        }

        final ChangeRequest changeRequest = getChangeRequestByIdWithoutPermissionCheck(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        final ChangeRequestStatus currentStatus = ChangeRequestStatus.fromCode(changeRequest.getStatus());
        if (currentStatus == null || !currentStatus.isDeletable()) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有草稿状态的变更请求可以删除");
        }

        changeRequest.setDeleted(true);
        changeRequest.setUpdaterId(userId);

        final int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "删除变更请求失败");
        }

        log.info("变更请求删除成功, id={}", changeRequestId);
    }

    @Override
    public ChangeRequest getChangeRequestById(final Long changeRequestId) {
        if (changeRequestId == null) {
            return null;
        }

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "未登录"));

        if (!permissionService.canAccessChangeRequest(currentUserId, changeRequestId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权访问此变更请求");
        }

        log.debug("查询变更请求详情, id={}", changeRequestId);
        final ChangeRequest changeRequest = changeRequestMapper.selectById(changeRequestId);
        if (changeRequest != null && !changeRequest.getDeleted()) {
            log.debug("变更请求查询成功, id={}, title={}", changeRequestId, changeRequest.getTitle());
            return changeRequest;
        }
        return null;
    }

    private ChangeRequest getChangeRequestByIdWithoutPermissionCheck(final Long changeRequestId) {
        if (changeRequestId == null) {
            return null;
        }
        final ChangeRequest changeRequest = changeRequestMapper.selectById(changeRequestId);
        if (changeRequest != null && !changeRequest.getDeleted()) {
            return changeRequest;
        }
        return null;
    }

    @Override
    public PageResult<ChangeRequest> listChangeRequests(final Long projectId, final Integer page, final Integer pageSize,
                                                      final String status, final Integer priority, final String impactLevel,
                                                      final Long assigneeId, final Long requesterId, final Long reviewerId,
                                                      final String keyword, final String tags) {
        log.debug("查询变更请求列表, projectId={}, page={}, pageSize={}, status={}, priority={}, impactLevel={}, assigneeId={}, requesterId={}, reviewerId={}, keyword={}, tags={}",
                projectId, page, pageSize, status, priority, impactLevel, assigneeId, requesterId, reviewerId, keyword, tags);

        final int effectivePage = (page == null || page < 1) ? 1 : page;
        final int effectivePageSize = (pageSize == null || pageSize < 1) ? 20 : pageSize;

        final LambdaQueryWrapper<ChangeRequest> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ChangeRequest::getDeleted, false);

        if (projectId != null) {
            queryWrapper.eq(ChangeRequest::getProjectId, projectId);
        }
        if (status != null && !status.isBlank()) {
            // status 列存储枚举 order（ChangeRequestStatusTypeHandler），查询须转数值
            final ChangeRequestStatus st = ChangeRequestStatus.fromCode(status);
            if (st != null) {
                queryWrapper.eq(ChangeRequest::getStatus, st.getOrder());
            }
        }
        if (priority != null) {
            queryWrapper.eq(ChangeRequest::getPriority, priority);
        }
        if (impactLevel != null && !impactLevel.isBlank()) {
            queryWrapper.eq(ChangeRequest::getImpactLevel, impactLevel);
        }
        if (assigneeId != null) {
            queryWrapper.eq(ChangeRequest::getAssigneeId, assigneeId);
        }
        if (requesterId != null) {
            queryWrapper.eq(ChangeRequest::getRequesterId, requesterId);
        }
        if (reviewerId != null) {
            queryWrapper.eq(ChangeRequest::getReviewerId, reviewerId);
        }
        if (keyword != null && !keyword.isBlank()) {
            final String keywordPattern = "%" + keyword.trim() + "%";
            queryWrapper.and(wrapper -> wrapper
                    .like(ChangeRequest::getTitle, keywordPattern)
                    .or()
                    .like(ChangeRequest::getDescription, keywordPattern)
            );
        }
        if (tags != null && !tags.isBlank()) {
            queryWrapper.like(ChangeRequest::getTags, tags);
        }

        queryWrapper.orderByDesc(ChangeRequest::getCreateTime);

        final Page<ChangeRequest> pageParam = new Page<>(effectivePage, effectivePageSize);
        final IPage<ChangeRequest> pageResult = changeRequestMapper.selectPage(pageParam, queryWrapper);

        final PageResult<ChangeRequest> result = PageResult.of(
                pageResult.getRecords(),
                pageResult.getTotal(),
                effectivePage,
                effectivePageSize
        );

        log.debug("变更请求列表查询完成, 总数={}, 当前页={}", result.getTotal(), result.getPage());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveChangeRequest(final Long changeRequestId, final String decision, String comments, final Long userId) {
        log.info("审批变更请求, id={}, decision={}, userId={}", changeRequestId, decision, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }
        if (decision == null || (!"APPROVED".equals(decision) && !"REJECTED".equals(decision))) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "审批决定无效");
        }

        if (!permissionService.canApproveChangeRequest(userId, changeRequestId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权审批此变更请求，需要项目管理员权限");
        }

        final ChangeRequest changeRequest = getChangeRequestByIdWithoutPermissionCheck(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        if (!ChangeRequestStatus.UNDER_REVIEW.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "变更请求当前状态不允许审批");
        }

        final String newStatus = "APPROVED".equals(decision) ?
                ChangeRequestStatus.APPROVED.getCode() : ChangeRequestStatus.REJECTED.getCode();
        changeRequest.setStatus(newStatus);
        changeRequest.setReviewerId(userId);
        changeRequest.setUpdaterId(userId);

        final int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "审批变更请求失败");
        }

        log.info("变更请求审批完成, id={}, status={}", changeRequestId, newStatus);

        // 审批通过 → 发布 change.approved 领域事件（ADR0005 / F1）
        // 事件经 OutboxEventWriter 同事务写入 tb_event_outbox，由 OutboxRelay 异步投递给
        // 通知/审计消费者。仅 APPROVED 发布（REJECTED 不在本次示范范围）。
        if ("APPROVED".equals(decision)) {
            final Project project = projectService.getById(changeRequest.getProjectId());
            final ChangeApprovedEvent event = new ChangeApprovedEvent(
                    changeRequestId,
                    userId,
                    changeRequest.getRequesterId(),
                    changeRequest.getTitle(),
                    changeRequest.getProjectId()
            );
            event.withOrganizationId(project != null ? project.getOrganizationId() : null);
            domainEventPublisher.publish(event);
        }
    }

    @Override
    public List<ChangeRequestImpact> getChangeRequestImpacts(final Long changeRequestId) {
        if (changeRequestId == null) {
            return List.of();
        }

        log.debug("查询变更请求影响分析, changeRequestId={}", changeRequestId);

        final LambdaQueryWrapper<ChangeRequestImpact> wrapper = new LambdaQueryWrapper<ChangeRequestImpact>()
                .eq(ChangeRequestImpact::getChangeRequestId, changeRequestId)
                .eq(ChangeRequestImpact::getDeleted, false)
                .orderByDesc(ChangeRequestImpact::getCreateTime);

        return changeRequestImpactMapper.selectList(wrapper).stream()
                .filter(impact -> !impact.getDeleted())
                .collect(Collectors.toList());
    }

    @Override
    public List<ChangeRequestImpact> analyzeChangeRequestImpact(final Long changeRequestId, final boolean forceRefresh) {
        log.info("执行变更请求影响分析, changeRequestId={}, forceRefresh={}", changeRequestId, forceRefresh);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        final List<ChangeRequestImpact> existingImpacts = getChangeRequestImpacts(changeRequestId);
        if (!forceRefresh && !existingImpacts.isEmpty()) {
            return existingImpacts;
        }

        final List<ChangeRequestImpact> impacts = changeRequestImpactAnalyzer.analyze(changeRequest);

        if (forceRefresh) {
            final LambdaQueryWrapper<ChangeRequestImpact> deleteWrapper = new LambdaQueryWrapper<ChangeRequestImpact>()
                    .eq(ChangeRequestImpact::getChangeRequestId, changeRequestId);
            changeRequestImpactMapper.delete(deleteWrapper);
        }

        if (!impacts.isEmpty()) {
            for (final ChangeRequestImpact impact : impacts) {
                impact.setChangeRequestId(changeRequestId);
                impact.setCreatorId(changeRequest.getRequesterId());
                impact.setUpdaterId(changeRequest.getRequesterId());
                impact.setDeleted(false);
                changeRequestImpactMapper.insert(impact);
            }
        }

        log.info("变更请求影响分析完成, changeRequestId={}, impactCount={}", changeRequestId, impacts.size());
        return impacts;
    }

    @Override
    public void validateImpactAnalysis(final Long impactId, final boolean isValid, final Long userId) {
        log.info("验证影响分析, impactId={}, isValid={}, userId={}", impactId, isValid, userId);

        if (impactId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "影响分析ID不能为空");
        }

        final ChangeRequestImpact impact = changeRequestImpactMapper.selectById(impactId);
        if (impact == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "影响分析不存在");
        }

        impact.setIsValid(isValid);
        impact.setVerifiedBy(userId);
        impact.setVerifiedAt(java.time.LocalDateTime.now());
        impact.setUpdaterId(userId);

        final int result = changeRequestImpactMapper.updateById(impact);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "验证影响分析失败");
        }

        log.info("影响分析验证完成, impactId={}", impactId);
    }

    @Override
    public PageResult<ChangeRequest> listChangeRequestsByUser(final Long userId, final Integer page, final Integer size, final String status) {
        return listChangeRequests(null, page, size, status, null, null, null, userId, null, null, null);
    }

    @Override
    public PageResult<ChangeRequest> listPendingApprovalChangeRequests(final Long reviewerId, final Integer page, final Integer size) {
        return listChangeRequests(null, page, size, ChangeRequestStatus.UNDER_REVIEW.getCode(), null, null, null, null, reviewerId, null, null);
    }

    @Override
    public int countChangeRequestsByProject(final Long projectId) {
        if (projectId == null) {
            return 0;
        }
        final LambdaQueryWrapper<ChangeRequest> wrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getProjectId, projectId)
                .eq(ChangeRequest::getDeleted, false);
        return Math.toIntExact(changeRequestMapper.selectCount(wrapper));
    }

    @Override
    public int countChangeRequestsByUser(final Long userId, final String status) {
        if (userId == null) {
            return 0;
        }
        final LambdaQueryWrapper<ChangeRequest> wrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getRequesterId, userId)
                .eq(ChangeRequest::getDeleted, false);
        if (status != null && !status.isBlank()) {
            final ChangeRequestStatus st = ChangeRequestStatus.fromCode(status);
            if (st != null) {
                wrapper.eq(ChangeRequest::getStatus, st.getOrder());
            }
        }
        return Math.toIntExact(changeRequestMapper.selectCount(wrapper));
    }

    @Override
    public int countPendingApprovalChangeRequests(final Long reviewerId) {
        if (reviewerId == null) {
            return 0;
        }
        final LambdaQueryWrapper<ChangeRequest> wrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getReviewerId, reviewerId)
                .eq(ChangeRequest::getStatus, ChangeRequestStatus.UNDER_REVIEW.getOrder())
                .eq(ChangeRequest::getDeleted, false);
        return Math.toIntExact(changeRequestMapper.selectCount(wrapper));
    }

    @Override
    public boolean hasChangeRequestPermission(final Long changeRequestId, final Long userId) {
        if (changeRequestId == null || userId == null) {
            return false;
        }

        final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            return false;
        }

        return userId.equals(changeRequest.getRequesterId())
                || projectService.isProjectMember(changeRequest.getProjectId(), userId);
    }

    @Override
    public boolean hasChangeRequestViewPermission(final Long changeRequestId, final Long userId) {
        return hasChangeRequestPermission(changeRequestId, userId);
    }

    @Override
    public boolean canApproveChangeRequest(final Long changeRequestId, final Long userId) {
        if (changeRequestId == null || userId == null) {
            return false;
        }

        final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            return false;
        }

        final Project project = projectService.getById(changeRequest.getProjectId());
        return project != null && project.getOwnerId().equals(userId);
    }

    @Override
    public void submitChangeRequest(final Long changeRequestId, final Long userId) {
        log.info("提交变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        if (!userId.equals(changeRequest.getRequesterId())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "没有权限提交此变更请求");
        }

        if (!ChangeRequestStatus.DRAFT.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有草稿状态的变更请求可以提交");
        }

        changeRequest.setStatus(ChangeRequestStatus.UNDER_REVIEW.getCode());
        changeRequest.setUpdaterId(userId);

        final int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "提交变更请求失败");
        }

        log.info("变更请求提交成功, id={}", changeRequestId);
    }

    @Override
    public void implementChangeRequest(final Long changeRequestId, final Long userId) {
        log.info("实施变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        if (!ChangeRequestStatus.APPROVED.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "变更请求当前状态不允许实施");
        }

        changeRequest.setStatus(ChangeRequestStatus.IMPLEMENTED.getCode());
        changeRequest.setUpdaterId(userId);

        final int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "实施变更请求失败");
        }

        log.info("变更请求实施成功, id={}", changeRequestId);
    }

    @Override
    public void closeChangeRequest(final Long changeRequestId, final Long userId) {
        log.info("关闭变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        if (!hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "没有权限关闭此变更请求");
        }

        if (!ChangeRequestStatus.IMPLEMENTED.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有已实施状态的变更请求可以关闭");
        }

        changeRequest.setStatus(ChangeRequestStatus.CLOSED.getCode());
        changeRequest.setUpdaterId(userId);

        final int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "关闭变更请求失败");
        }

        log.info("变更请求关闭成功, id={}", changeRequestId);
    }

    @Override
    public void reopenChangeRequest(final Long changeRequestId, final Long userId) {
        log.info("重新打开变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        if (!hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "没有权限重新打开此变更请求");
        }

        if (!(ChangeRequestStatus.CLOSED.getCode().equals(changeRequest.getStatus())
                || ChangeRequestStatus.REJECTED.getCode().equals(changeRequest.getStatus()))) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有已关闭或已驳回状态的变更请求可以重新打开");
        }

        changeRequest.setStatus(ChangeRequestStatus.DRAFT.getCode());
        changeRequest.setUpdaterId(userId);

        final int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "重新打开变更请求失败");
        }

        log.info("变更请求重新打开成功, id={}", changeRequestId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelChangeRequest(final Long changeRequestId, final Long userId) {
        log.info("取消变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        if (!hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "没有权限取消此变更请求");
        }

        if (!(ChangeRequestStatus.DRAFT.getCode().equals(changeRequest.getStatus())
                || ChangeRequestStatus.SUBMITTED.getCode().equals(changeRequest.getStatus())
                || ChangeRequestStatus.UNDER_REVIEW.getCode().equals(changeRequest.getStatus()))) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有草稿、已提交或审批中状态的变更请求可以取消");
        }

        changeRequest.setStatus(ChangeRequestStatus.CANCELLED.getCode());
        changeRequest.setUpdaterId(userId);

        final int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "取消变更请求失败");
        }

        log.info("变更请求取消成功, id={}", changeRequestId);
    }

    @Override
    public List<ChangeRequestApproval> getChangeRequestApprovalHistory(final Long changeRequestId) {
        log.debug("查询变更请求审批历史, changeRequestId={}", changeRequestId);

        if (changeRequestId == null) {
            return List.of();
        }

        try {
            final List<ChangeRequestApproval> approvals = changeRequestApprovalMapper.findByChangeRequestId(changeRequestId);
            log.debug("查询审批历史成功, changeRequestId={}, count={}", changeRequestId, approvals.size());
            return approvals;
        } catch (Exception e) {
            log.error("查询审批历史失败, changeRequestId={}", changeRequestId, e);
            return List.of();
        }
    }

    @Override
    public ChangeRequestTimelineResponse getTimeline(final Long changeRequestId, final Long userId) {
        log.info("获取变更请求时间线, changeRequestId={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        if (!hasChangeRequestViewPermission(changeRequestId, userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限查看此变更请求的时间线");
        }

        final ChangeRequest changeRequest = getChangeRequestByIdWithoutPermissionCheck(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        return changeRequestTimelineBuilder.buildTimeline(changeRequest);
    }

    @Override
    public int getChangeRequestCommentCount(final Long changeRequestId) {
        log.debug("统计变更请求评论数量, changeRequestId={}", changeRequestId);

        if (changeRequestId == null) {
            return 0;
        }

        try {
            final int count = commentMapper.countByEntityTypeAndEntityId("CHANGE_REQUEST", changeRequestId);
            log.debug("评论数量统计成功, changeRequestId={}, count={}", changeRequestId, count);
            return count;
        } catch (Exception e) {
            log.error("统计评论数量失败, changeRequestId={}", changeRequestId, e);
            return 0;
        }
    }

    @Override
    public int getChangeRequestImpactCount(final Long changeRequestId) {
        if (changeRequestId == null) {
            return 0;
        }
        final LambdaQueryWrapper<ChangeRequestImpact> wrapper = new LambdaQueryWrapper<ChangeRequestImpact>()
                .eq(ChangeRequestImpact::getChangeRequestId, changeRequestId)
                .eq(ChangeRequestImpact::getDeleted, false);
        return Math.toIntExact(changeRequestImpactMapper.selectCount(wrapper));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BatchOperationResult<Long> batchUpdateChangeRequestStatus(final List<Long> changeRequestIds, final String status, final Long userId) {
        if (changeRequestIds == null || changeRequestIds.isEmpty()) {
            return BatchOperationResult.create(0);
        }

        log.info("批量更新变更请求状态, count={}, status={}, userId={}", changeRequestIds.size(), status, userId);

        final ChangeRequestStatus targetStatus = ChangeRequestStatus.fromCode(status);
        if (targetStatus == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "无效的状态值: " + status);
        }

        final BatchOperationResult<Long> result = BatchOperationResult.create(changeRequestIds.size());

        for (final Long changeRequestId : changeRequestIds) {
            try {
                final ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
                if (changeRequest == null) {
                    result.addFailure(changeRequestId, "变更请求不存在");
                    continue;
                }

                final ChangeRequestStatus currentStatus = ChangeRequestStatus.fromCode(changeRequest.getStatus());
                if (currentStatus != null && !currentStatus.canTransitionTo(targetStatus)) {
                    result.addFailure(changeRequestId,
                        String.format("不允许从%s状态转换到%s状态", currentStatus.getDescription(), targetStatus.getDescription()));
                    continue;
                }

                changeRequest.setStatus(status);
                changeRequest.setUpdaterId(userId);
                changeRequestMapper.updateById(changeRequest);

                result.addSuccess(changeRequestId);
            } catch (Exception e) {
                log.error("批量更新变更请求状态失败, id={}, error={}", changeRequestId, e.getMessage(), e);
                result.addFailure(changeRequestId, e.getMessage());
            }
        }

        log.info("批量更新变更请求状态完成, 总数={}, 成功={}, 失败={}",
                result.getTotal(), result.getSuccessCount(), result.getFailureCount());

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public ChangeRequestStatistics getChangeRequestStatistics(final Long projectId) {
        if (projectId == null) {
            return new ChangeRequestStatistics();
        }

        final ChangeRequestStatistics statistics = new ChangeRequestStatistics();

        final LambdaQueryWrapper<ChangeRequest> totalWrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getProjectId, projectId)
                .eq(ChangeRequest::getDeleted, false);
        statistics.setTotalCount(Math.toIntExact(changeRequestMapper.selectCount(totalWrapper)));

        statistics.setDraftCount(countByStatus(projectId, ChangeRequestStatus.DRAFT.getCode()));
        statistics.setSubmittedCount(countByStatus(projectId, ChangeRequestStatus.SUBMITTED.getCode()));
        statistics.setUnderReviewCount(countByStatus(projectId, ChangeRequestStatus.UNDER_REVIEW.getCode()));
        statistics.setApprovedCount(countByStatus(projectId, ChangeRequestStatus.APPROVED.getCode()));
        statistics.setRejectedCount(countByStatus(projectId, ChangeRequestStatus.REJECTED.getCode()));
        statistics.setImplementedCount(countByStatus(projectId, ChangeRequestStatus.IMPLEMENTED.getCode()));
        statistics.setClosedCount(countByStatus(projectId, ChangeRequestStatus.CLOSED.getCode()));

        return statistics;
    }

    private int countByStatus(final Long projectId, final String status) {
        final ChangeRequestStatus st = ChangeRequestStatus.fromCode(status);
        if (st == null) {
            return 0;
        }
        final LambdaQueryWrapper<ChangeRequest> wrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getProjectId, projectId)
                .eq(ChangeRequest::getStatus, st.getOrder())
                .eq(ChangeRequest::getDeleted, false);
        return Math.toIntExact(changeRequestMapper.selectCount(wrapper));
    }
}
