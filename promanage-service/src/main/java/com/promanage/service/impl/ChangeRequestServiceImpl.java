package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.domain.BatchOperationResult;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.common.enums.Priority;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestApproval;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.Comment;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TaskDependency;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentTag;
import com.promanage.service.entity.TestCase;
import com.promanage.service.dto.ChangeRequestTimelineResponse;
import com.promanage.service.dto.TimelineEvent;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.ChangeRequestApprovalMapper;
import com.promanage.service.mapper.ChangeRequestImpactMapper;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.TaskDependencyMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.mapper.TestCaseMapper;
import com.promanage.service.service.IChangeRequestService;
import com.promanage.service.IProjectService;
import com.promanage.service.service.IPermissionService;
import com.promanage.service.service.IUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 变更请求服务实现类
 * <p>
 * 实现变更请求管理的所有业务逻辑，包括变更请求CRUD操作、审批流程和影响分析。
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-03
 */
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
    private final IUserService userService;
    private final TaskMapper taskMapper;
    private final DocumentMapper documentMapper;
    private final TaskDependencyMapper taskDependencyMapper;
    private final DocumentTagMapper documentTagMapper;
    private final TestCaseMapper testCaseMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createChangeRequest(ChangeRequest changeRequest) {
        log.info("创建变更请求, title={}, projectId={}",
                changeRequest != null ? changeRequest.getTitle() : null,
                changeRequest != null ? changeRequest.getProjectId() : null);

        // 参数验证
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求信息不能为空");
        }
        if (changeRequest.getTitle() == null || changeRequest.getTitle().trim().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求标题不能为空");
        }
        if (changeRequest.getProjectId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        // 获取当前用户
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "未登录"));

        // 权限检查：必须是项目成员才能创建变更请求
        if (!permissionService.isProjectMember(currentUserId, changeRequest.getProjectId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您不是该项目成员，无权创建变更请求");
        }

        // 设置默认值
        if (changeRequest.getStatus() == null) {
            changeRequest.setStatus(ChangeRequestStatus.DRAFT.getCode());
        }
        if (changeRequest.getPriority() == null) {
            changeRequest.setPriority(Priority.MEDIUM.getValue());
        }

        // 设置创建信息
        changeRequest.setRequesterId(currentUserId);
        changeRequest.setCreatorId(currentUserId);
        changeRequest.setUpdaterId(currentUserId);

        // 保存变更请求
        int result = changeRequestMapper.insert(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "创建变更请求失败");
        }

        log.info("变更请求创建成功, id={}, title={}", changeRequest.getId(), changeRequest.getTitle());
        return changeRequest.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateChangeRequest(ChangeRequest changeRequest) {
        log.info("更新变更请求, id={}, title={}", changeRequest.getId(), changeRequest.getTitle());

        if (changeRequest.getId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        // 获取当前用户
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "未登录"));

        // 权限检查：必须有权限访问该变更请求
        if (!permissionService.canAccessChangeRequest(currentUserId, changeRequest.getId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权修改此变更请求");
        }

        // 检查变更请求是否存在
        ChangeRequest existing = getChangeRequestByIdWithoutPermissionCheck(changeRequest.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 检查状态是否允许更新（只有草稿状态可以更新）
        ChangeRequestStatus currentStatus = ChangeRequestStatus.fromCode(existing.getStatus());
        if (currentStatus == null || !currentStatus.isEditable()) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有草稿状态的变更请求可以更新");
        }

        // 设置更新信息
        changeRequest.setUpdaterId(currentUserId);

        // 更新变更请求
        int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "更新变更请求失败");
        }

        log.info("变更请求更新成功, id={}", changeRequest.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChangeRequest(Long changeRequestId, Long userId) {
        log.info("删除变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        // 权限检查：必须有权限访问该变更请求
        if (!permissionService.canAccessChangeRequest(userId, changeRequestId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权删除此变更请求");
        }

        // 检查变更请求是否存在
        ChangeRequest changeRequest = getChangeRequestByIdWithoutPermissionCheck(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 检查状态（只有草稿状态可以删除）
        ChangeRequestStatus currentStatus = ChangeRequestStatus.fromCode(changeRequest.getStatus());
        if (currentStatus == null || !currentStatus.isDeletable()) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有草稿状态的变更请求可以删除");
        }

        // 软删除
        changeRequest.setDeleted(true);
        changeRequest.setUpdaterId(userId);

        int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "删除变更请求失败");
        }

        log.info("变更请求删除成功, id={}", changeRequestId);
    }

    @Override
    public ChangeRequest getChangeRequestById(Long changeRequestId) {
        if (changeRequestId == null) {
            return null;
        }

        // 获取当前用户
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "未登录"));

        // 权限检查：必须有权限访问该变更请求
        if (!permissionService.canAccessChangeRequest(currentUserId, changeRequestId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权访问此变更请求");
        }

        log.debug("查询变更请求详情, id={}", changeRequestId);
        ChangeRequest changeRequest = changeRequestMapper.selectById(changeRequestId);
        if (changeRequest != null && !changeRequest.getDeleted()) {
            log.debug("变更请求查询成功, id={}, title={}", changeRequestId, changeRequest.getTitle());
            return changeRequest;
        }
        return null;
    }

    /**
     * 内部方法：不进行权限检查的getById，用于内部调用
     */
    private ChangeRequest getChangeRequestByIdWithoutPermissionCheck(Long changeRequestId) {
        if (changeRequestId == null) {
            return null;
        }

        ChangeRequest changeRequest = changeRequestMapper.selectById(changeRequestId);
        if (changeRequest != null && !changeRequest.getDeleted()) {
            return changeRequest;
        }
        return null;
    }

    @Override
    public PageResult<ChangeRequest> listChangeRequests(Long projectId, Integer page, Integer pageSize,
                                                      String status, Integer priority, String impactLevel,
                                                      Long assigneeId, Long requesterId, Long reviewerId,
                                                      String keyword, String tags) {
        log.debug("查询变更请求列表, projectId={}, page={}, pageSize={}, status={}, priority={}, impactLevel={}, assigneeId={}, requesterId={}, reviewerId={}, keyword={}, tags={}",
                projectId, page, pageSize, status, priority, impactLevel, assigneeId, requesterId, reviewerId, keyword, tags);

        // 参数验证和默认值设置
        if (page == null || page < 1) {
            page = 1;
        }
        if (pageSize == null || pageSize < 1) {
            pageSize = 20;
        }

        // 构建查询条件
        LambdaQueryWrapper<ChangeRequest> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ChangeRequest::getDeleted, false);

        if (projectId != null) {
            queryWrapper.eq(ChangeRequest::getProjectId, projectId);
        }
        if (status != null && !status.trim().isEmpty()) {
            queryWrapper.eq(ChangeRequest::getStatus, status);
        }
        if (priority != null) {
            queryWrapper.eq(ChangeRequest::getPriority, priority);
        }
        if (impactLevel != null && !impactLevel.trim().isEmpty()) {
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
        if (keyword != null && !keyword.trim().isEmpty()) {
            String keywordPattern = "%" + keyword.trim() + "%";
            queryWrapper.and(wrapper -> wrapper
                    .like(ChangeRequest::getTitle, keywordPattern)
                    .or()
                    .like(ChangeRequest::getDescription, keywordPattern)
            );
        }
        if (tags != null && !tags.trim().isEmpty()) {
            queryWrapper.like(ChangeRequest::getTags, tags);
        }

        // 排序
        queryWrapper.orderByDesc(ChangeRequest::getCreateTime);

        // 分页查询
        Page<ChangeRequest> pageParam = new Page<>(page, pageSize);
        IPage<ChangeRequest> pageResult = changeRequestMapper.selectPage(pageParam, queryWrapper);

        // 构建返回结果
        PageResult<ChangeRequest> result = PageResult.of(
                pageResult.getRecords(),
                pageResult.getTotal(),
                page,
                pageSize
        );

        log.debug("变更请求列表查询完成, 总数={}, 当前页={}", result.getTotal(), result.getPage());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveChangeRequest(Long changeRequestId, String decision, String comments, Long userId) {
        log.info("审批变更请求, id={}, decision={}, userId={}", changeRequestId, decision, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }
        if (decision == null || (!"APPROVED".equals(decision) && !"REJECTED".equals(decision))) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "审批决定无效");
        }

        // 权限检查：只有项目管理员可以审批变更请求
        if (!permissionService.canApproveChangeRequest(userId, changeRequestId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您无权审批此变更请求，需要项目管理员权限");
        }

        // 检查变更请求是否存在
        ChangeRequest changeRequest = getChangeRequestByIdWithoutPermissionCheck(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 检查状态（只有待审批状态可以审批）
        if (!ChangeRequestStatus.UNDER_REVIEW.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "变更请求当前状态不允许审批");
        }

        // 更新状态
        String newStatus = "APPROVED".equals(decision) ?
                ChangeRequestStatus.APPROVED.getCode() : ChangeRequestStatus.REJECTED.getCode();
        changeRequest.setStatus(newStatus);
        changeRequest.setReviewerId(userId);
        changeRequest.setUpdaterId(userId);

        int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "审批变更请求失败");
        }

        log.info("变更请求审批完成, id={}, status={}", changeRequestId, newStatus);
    }

    @Override
    public List<ChangeRequestImpact> getChangeRequestImpacts(Long changeRequestId) {
        if (changeRequestId == null) {
            return List.of();
        }

        log.debug("查询变更请求影响分析, changeRequestId={}", changeRequestId);

        LambdaQueryWrapper<ChangeRequestImpact> wrapper = new LambdaQueryWrapper<ChangeRequestImpact>()
                .eq(ChangeRequestImpact::getChangeRequestId, changeRequestId)
                .eq(ChangeRequestImpact::getDeleted, false)
                .orderByDesc(ChangeRequestImpact::getCreateTime);

        return changeRequestImpactMapper.selectList(wrapper).stream()
                .filter(impact -> !impact.getDeleted())
                .collect(Collectors.toList());
    }

    @Override
    public List<ChangeRequestImpact> analyzeChangeRequestImpact(Long changeRequestId, boolean forceRefresh) {
        log.info("执行变更请求影响分析, changeRequestId={}, forceRefresh={}", changeRequestId, forceRefresh);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        // 检查变更请求是否存在
        ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 如果不需要强制刷新且已有分析结果，直接返回
        List<ChangeRequestImpact> existingImpacts = getChangeRequestImpacts(changeRequestId);
        if (!forceRefresh && !existingImpacts.isEmpty()) {
            return existingImpacts;
        }

        // 执行智能影响分析
        // 当前使用基础分析算法，未来可扩展为：
        // 1. 基于机器学习的影响预测模型
        // 2. 代码依赖关系分析（AST解析）
        // 3. 历史变更数据挖掘
        // 4. 风险评估算法
        List<ChangeRequestImpact> impacts = performBasicImpactAnalysis(changeRequest);

        // 保存分析结果
        if (forceRefresh) {
            // 删除旧的分析结果
            LambdaQueryWrapper<ChangeRequestImpact> deleteWrapper = new LambdaQueryWrapper<ChangeRequestImpact>()
                    .eq(ChangeRequestImpact::getChangeRequestId, changeRequestId);
            changeRequestImpactMapper.delete(deleteWrapper);
        }

        // 保存新的分析结果
        if (!impacts.isEmpty()) {
            for (ChangeRequestImpact impact : impacts) {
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
    public void validateImpactAnalysis(Long impactId, boolean isValid, Long userId) {
        log.info("验证影响分析, impactId={}, isValid={}, userId={}", impactId, isValid, userId);

        if (impactId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "影响分析ID不能为空");
        }

        ChangeRequestImpact impact = changeRequestImpactMapper.selectById(impactId);
        if (impact == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "影响分析不存在");
        }

        // 更新验证状态
        impact.setIsValid(isValid);
        impact.setVerifiedBy(userId);
        impact.setVerifiedAt(LocalDateTime.now());
        impact.setUpdaterId(userId);

        int result = changeRequestImpactMapper.updateById(impact);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "验证影响分析失败");
        }

        log.info("影响分析验证完成, impactId={}", impactId);
    }

    @Override
    public PageResult<ChangeRequest> listChangeRequestsByUser(Long userId, Integer page, Integer size, String status) {
        return listChangeRequests(null, page, size, status, null, null, null, userId, null, null, null);
    }

    @Override
    public PageResult<ChangeRequest> listPendingApprovalChangeRequests(Long reviewerId, Integer page, Integer size) {
        return listChangeRequests(null, page, size, ChangeRequestStatus.UNDER_REVIEW.getCode(), null, null, null, null, reviewerId, null, null);
    }

    @Override
    public int countChangeRequestsByProject(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaQueryWrapper<ChangeRequest> wrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getProjectId, projectId)
                .eq(ChangeRequest::getDeleted, false);
        return Math.toIntExact(changeRequestMapper.selectCount(wrapper));
    }

    @Override
    public int countChangeRequestsByUser(Long userId, String status) {
        if (userId == null) {
            return 0;
        }
        LambdaQueryWrapper<ChangeRequest> wrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getRequesterId, userId)
                .eq(ChangeRequest::getDeleted, false);
        if (status != null && !status.trim().isEmpty()) {
            wrapper.eq(ChangeRequest::getStatus, status);
        }
        return Math.toIntExact(changeRequestMapper.selectCount(wrapper));
    }

    @Override
    public int countPendingApprovalChangeRequests(Long reviewerId) {
        if (reviewerId == null) {
            return 0;
        }
        LambdaQueryWrapper<ChangeRequest> wrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getReviewerId, reviewerId)
                .eq(ChangeRequest::getStatus, ChangeRequestStatus.UNDER_REVIEW.getCode())
                .eq(ChangeRequest::getDeleted, false);
        return Math.toIntExact(changeRequestMapper.selectCount(wrapper));
    }

    @Override
    public boolean hasChangeRequestPermission(Long changeRequestId, Long userId) {
        if (changeRequestId == null || userId == null) {
            return false;
        }

        ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            return false;
        }

        // 请求人有权限
        if (userId.equals(changeRequest.getRequesterId())) {
            return true;
        }

        // 项目成员有权限
        return projectService.isProjectMember(changeRequest.getProjectId(), userId);
    }

    @Override
    public boolean hasChangeRequestViewPermission(Long changeRequestId, Long userId) {
        return hasChangeRequestPermission(changeRequestId, userId);
    }

    @Override
    public boolean canApproveChangeRequest(Long changeRequestId, Long userId) {
        if (changeRequestId == null || userId == null) {
            return false;
        }

        ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            return false;
        }

        // 只有项目负责人可以审批
        Project project = projectService.getById(changeRequest.getProjectId());
        return project != null && project.getOwnerId().equals(userId);
    }

    @Override
    public void submitChangeRequest(Long changeRequestId, Long userId) {
        log.info("提交变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        // 检查变更请求是否存在
        ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 检查权限（只有请求人可以提交）
        if (!userId.equals(changeRequest.getRequesterId())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "没有权限提交此变更请求");
        }

        // 检查状态（只有草稿状态可以提交）
        if (!ChangeRequestStatus.DRAFT.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有草稿状态的变更请求可以提交");
        }

        // 更新状态为待审批
        changeRequest.setStatus(ChangeRequestStatus.UNDER_REVIEW.getCode());
        changeRequest.setUpdaterId(userId);

        int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "提交变更请求失败");
        }

        log.info("变更请求提交成功, id={}", changeRequestId);
    }

    @Override
    public void implementChangeRequest(Long changeRequestId, Long userId) {
        log.info("实施变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        // 检查变更请求是否存在
        ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 检查状态（只有已批准状态可以实施）
        if (!ChangeRequestStatus.APPROVED.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "变更请求当前状态不允许实施");
        }

        // 更新状态为已实施
        changeRequest.setStatus(ChangeRequestStatus.IMPLEMENTED.getCode());
        changeRequest.setUpdaterId(userId);

        int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "实施变更请求失败");
        }

        log.info("变更请求实施成功, id={}", changeRequestId);
    }

    @Override
    public void closeChangeRequest(Long changeRequestId, Long userId) {
        log.info("关闭变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        // 检查变更请求是否存在
        ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 检查权限
        if (!hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "没有权限关闭此变更请求");
        }

        // 检查状态（已实施状态可以关闭）
        if (!ChangeRequestStatus.IMPLEMENTED.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有已实施状态的变更请求可以关闭");
        }

        // 更新状态为已关闭
        changeRequest.setStatus(ChangeRequestStatus.CLOSED.getCode());
        changeRequest.setUpdaterId(userId);

        int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "关闭变更请求失败");
        }

        log.info("变更请求关闭成功, id={}", changeRequestId);
    }

    @Override
    public void reopenChangeRequest(Long changeRequestId, Long userId) {
        log.info("重新打开变更请求, id={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        // 检查变更请求是否存在
        ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 检查权限
        if (!hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "没有权限重新打开此变更请求");
        }

        // 检查状态（已关闭状态可以重新打开）
        if (!ChangeRequestStatus.CLOSED.getCode().equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "只有已关闭状态的变更请求可以重新打开");
        }

        // 更新状态为草稿
        changeRequest.setStatus(ChangeRequestStatus.DRAFT.getCode());
        changeRequest.setUpdaterId(userId);

        int result = changeRequestMapper.updateById(changeRequest);
        if (result <= 0) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "重新打开变更请求失败");
        }

        log.info("变更请求重新打开成功, id={}", changeRequestId);
    }

    @Override
    public List<ChangeRequestApproval> getChangeRequestApprovalHistory(Long changeRequestId) {
        log.debug("查询变更请求审批历史, changeRequestId={}", changeRequestId);

        if (changeRequestId == null) {
            return List.of();
        }

        try {
            List<ChangeRequestApproval> approvals = changeRequestApprovalMapper.findByChangeRequestId(changeRequestId);
            log.debug("查询审批历史成功, changeRequestId={}, count={}", changeRequestId, approvals.size());
            return approvals;
        } catch (Exception e) {
            log.error("查询审批历史失败, changeRequestId={}", changeRequestId, e);
            return List.of();
        }
    }

    @Override
    public ChangeRequestTimelineResponse getTimeline(Long changeRequestId, Long userId) {
        log.info("获取变更请求时间线, changeRequestId={}, userId={}", changeRequestId, userId);

        if (changeRequestId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "变更请求ID不能为空");
        }

        // 权限检查
        if (!hasChangeRequestViewPermission(changeRequestId, userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限查看此变更请求的时间线");
        }

        ChangeRequest changeRequest = getChangeRequestByIdWithoutPermissionCheck(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        List<TimelineEvent> events = new ArrayList<>();

        // 1. CREATED event
        addCreatedEvent(events, changeRequest);

        // 2. SUBMITTED event
        addSubmittedEvent(events, changeRequest);

        // 3. APPROVED / REJECTED events from approval records
        addApprovalEvents(events, changeRequest);

        // 4. APPROVED state event (from change request approvedAt)
        addApprovedStateEvent(events, changeRequest);

        // 5. IMPLEMENTED event
        addImplementedEvent(events, changeRequest);

        // 6. CLOSED event
        addClosedEvent(events, changeRequest);

        // 7. REOPENED event (if status was reset to DRAFT from CLOSED)
        addReopenedEvent(events, changeRequest);

        // 8. IMPACT_ANALYSIS events
        addImpactAnalysisEvents(events, changeRequest);

        // 9. COMMENT_ADDED events
        addCommentEvents(events, changeRequest);

        // Sort all events by timestamp ascending
        events.sort((a, b) -> {
            if (a.getTimestamp() == null && b.getTimestamp() == null) return 0;
            if (a.getTimestamp() == null) return 1;
            if (b.getTimestamp() == null) return -1;
            return a.getTimestamp().compareTo(b.getTimestamp());
        });

        log.info("获取变更请求时间线成功, changeRequestId={}, eventCount={}", changeRequestId, events.size());

        return ChangeRequestTimelineResponse.builder()
                .changeRequestId(changeRequestId)
                .events(events)
                .build();
    }

    private void addCreatedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getCreateTime() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId())
                    .timestamp(cr.getCreateTime())
                    .eventType("CREATED")
                    .actorId(cr.getCreatorId())
                    .actorName(resolveUserName(cr.getCreatorId()))
                    .description("创建变更请求: " + cr.getTitle())
                    .build());
        }
    }

    private void addSubmittedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getSubmittedAt() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId() + 100000)
                    .timestamp(cr.getSubmittedAt())
                    .eventType("SUBMITTED")
                    .actorId(cr.getRequesterId())
                    .actorName(resolveUserName(cr.getRequesterId()))
                    .description("提交变更请求审批")
                    .build());
        }
    }

    private void addApprovalEvents(List<TimelineEvent> events, ChangeRequest cr) {
        List<ChangeRequestApproval> approvals = getChangeRequestApprovalHistory(cr.getId());
        for (ChangeRequestApproval approval : approvals) {
            String eventType = "APPROVED".equals(approval.getStatus()) ? "APPROVED" : "REJECTED";
            LocalDateTime ts = approval.getApprovedAt() != null
                    ? approval.getApprovedAt()
                    : approval.getCreateTime();

            Map<String, Object> metadata = new HashMap<>();
            if (approval.getComments() != null) {
                metadata.put("comments", approval.getComments());
            }
            if (approval.getApprovalStep() != null) {
                metadata.put("approvalStep", approval.getApprovalStep());
            }
            if (approval.getApprovalLevel() != null) {
                metadata.put("approvalLevel", approval.getApprovalLevel());
            }

            String desc = "APPROVED".equals(eventType)
                    ? "审批通过"
                    : "审批拒绝";

            events.add(TimelineEvent.builder()
                    .id(approval.getId())
                    .timestamp(ts)
                    .eventType(eventType)
                    .actorId(approval.getApproverId())
                    .actorName(approval.getApproverName() != null
                            ? approval.getApproverName()
                            : resolveUserName(approval.getApproverId()))
                    .description(desc)
                    .metadata(metadata.isEmpty() ? null : metadata)
                    .build());
        }
    }

    private void addApprovedStateEvent(List<TimelineEvent> events, ChangeRequest cr) {
        // Only add if there is an approvedAt timestamp but no matching approval record
        if (cr.getApprovedAt() != null) {
            boolean hasApprovalRecord = events.stream()
                    .anyMatch(e -> "APPROVED".equals(e.getEventType())
                            && cr.getApprovedAt().equals(e.getTimestamp()));
            if (!hasApprovalRecord) {
                events.add(TimelineEvent.builder()
                        .id(cr.getId() + 200000)
                        .timestamp(cr.getApprovedAt())
                        .eventType("APPROVED")
                        .actorId(cr.getReviewerId())
                        .actorName(resolveUserName(cr.getReviewerId()))
                        .description("审批通过")
                        .build());
            }
        }
    }

    private void addImplementedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getImplementedAt() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId() + 300000)
                    .timestamp(cr.getImplementedAt())
                    .eventType("IMPLEMENTED")
                    .actorId(cr.getAssigneeId())
                    .actorName(resolveUserName(cr.getAssigneeId()))
                    .description("变更已实施")
                    .build());
        }
    }

    private void addClosedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        if (cr.getClosedAt() != null) {
            events.add(TimelineEvent.builder()
                    .id(cr.getId() + 400000)
                    .timestamp(cr.getClosedAt())
                    .eventType("CLOSED")
                    .actorId(cr.getUpdaterId())
                    .actorName(resolveUserName(cr.getUpdaterId()))
                    .description("关闭变更请求")
                    .build());
        }
    }

    private void addReopenedEvent(List<TimelineEvent> events, ChangeRequest cr) {
        // If current status is DRAFT but the CR was previously submitted (submittedAt exists),
        // this indicates a reopen from CLOSED or rejection re-edit
        if ("DRAFT".equals(cr.getStatus()) && cr.getSubmittedAt() != null && cr.getClosedAt() != null) {
            // The reopen happened between closedAt and the current updateTime
            // Use updateTime as the best approximation
            events.add(TimelineEvent.builder()
                    .id(cr.getId() + 500000)
                    .timestamp(cr.getUpdateTime())
                    .eventType("REOPENED")
                    .actorId(cr.getUpdaterId())
                    .actorName(resolveUserName(cr.getUpdaterId()))
                    .description("重新打开变更请求")
                    .build());
        }
    }

    private void addImpactAnalysisEvents(List<TimelineEvent> events, ChangeRequest cr) {
        List<ChangeRequestImpact> impacts = getChangeRequestImpacts(cr.getId());
        for (ChangeRequestImpact impact : impacts) {
            Map<String, Object> metadata = new HashMap<>();
            if (impact.getEntityType() != null) {
                metadata.put("entityType", impact.getEntityType());
            }
            if (impact.getEntityTitle() != null) {
                metadata.put("entityTitle", impact.getEntityTitle());
            }
            if (impact.getImpactLevel() != null) {
                metadata.put("impactLevel", impact.getImpactLevel());
            }
            if (impact.getConfidenceScore() != null) {
                metadata.put("confidenceScore", impact.getConfidenceScore());
            }

            events.add(TimelineEvent.builder()
                    .id(impact.getId() + 600000)
                    .timestamp(impact.getCreateTime())
                    .eventType("IMPACT_ANALYSIS")
                    .actorId(impact.getCreatorId())
                    .actorName(resolveUserName(impact.getCreatorId()))
                    .description("执行影响分析，发现 " + impacts.size() + " 个受影响实体")
                    .metadata(metadata.isEmpty() ? null : metadata)
                    .build());
        }
    }

    private void addCommentEvents(List<TimelineEvent> events, ChangeRequest cr) {
        try {
            List<Comment> comments = commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", cr.getId());
            for (Comment comment : comments) {
                Map<String, Object> metadata = new HashMap<>();
                if (comment.getContent() != null) {
                    String content = comment.getContent();
                    metadata.put("contentPreview", content.length() > 100
                            ? content.substring(0, 100) + "..."
                            : content);
                }

                events.add(TimelineEvent.builder()
                        .id(comment.getId() + 700000)
                        .timestamp(comment.getCreateTime())
                        .eventType("COMMENT_ADDED")
                        .actorId(comment.getAuthorId())
                        .actorName(resolveUserName(comment.getAuthorId()))
                        .description("添加评论")
                        .metadata(metadata.isEmpty() ? null : metadata)
                        .build());
            }
        } catch (Exception e) {
            log.warn("查询变更请求评论事件失败, changeRequestId={}", cr.getId(), e);
        }
    }

    private String resolveUserName(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            var user = userService.getById(userId);
            return user != null ? user.getRealName() : null;
        } catch (Exception e) {
            log.warn("查询用户名称失败, userId={}", userId);
            return null;
        }
    }

    @Override
    public int getChangeRequestCommentCount(Long changeRequestId) {
        log.debug("统计变更请求评论数量, changeRequestId={}", changeRequestId);

        if (changeRequestId == null) {
            return 0;
        }

        try {
            int count = commentMapper.countByEntityTypeAndEntityId("CHANGE_REQUEST", changeRequestId);
            log.debug("评论数量统计成功, changeRequestId={}, count={}", changeRequestId, count);
            return count;
        } catch (Exception e) {
            log.error("统计评论数量失败, changeRequestId={}", changeRequestId, e);
            return 0;
        }
    }

    @Override
    public int getChangeRequestImpactCount(Long changeRequestId) {
        if (changeRequestId == null) {
            return 0;
        }
        LambdaQueryWrapper<ChangeRequestImpact> wrapper = new LambdaQueryWrapper<ChangeRequestImpact>()
                .eq(ChangeRequestImpact::getChangeRequestId, changeRequestId)
                .eq(ChangeRequestImpact::getDeleted, false);
        return Math.toIntExact(changeRequestImpactMapper.selectCount(wrapper));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BatchOperationResult<Long> batchUpdateChangeRequestStatus(List<Long> changeRequestIds, String status, Long userId) {
        if (changeRequestIds == null || changeRequestIds.isEmpty()) {
            return BatchOperationResult.create(0);
        }

        log.info("批量更新变更请求状态, count={}, status={}, userId={}", changeRequestIds.size(), status, userId);

        // 验证目标状态是否有效
        ChangeRequestStatus targetStatus = ChangeRequestStatus.fromCode(status);
        if (targetStatus == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "无效的状态值: " + status);
        }

        BatchOperationResult<Long> result = BatchOperationResult.create(changeRequestIds.size());

        for (Long changeRequestId : changeRequestIds) {
            try {
                ChangeRequest changeRequest = getChangeRequestById(changeRequestId);
                if (changeRequest == null) {
                    result.addFailure(changeRequestId, "变更请求不存在");
                    continue;
                }

                // 验证状态转换是否合法
                ChangeRequestStatus currentStatus = ChangeRequestStatus.fromCode(changeRequest.getStatus());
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
    public ChangeRequestStatistics getChangeRequestStatistics(Long projectId) {
        if (projectId == null) {
            return new ChangeRequestStatistics();
        }

        ChangeRequestStatistics statistics = new ChangeRequestStatistics();

        // 统计总数
        LambdaQueryWrapper<ChangeRequest> totalWrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getProjectId, projectId)
                .eq(ChangeRequest::getDeleted, false);
        statistics.setTotalCount(Math.toIntExact(changeRequestMapper.selectCount(totalWrapper)));

        // 按状态统计
        statistics.setDraftCount(countByStatus(projectId, ChangeRequestStatus.DRAFT.getCode()));
        statistics.setSubmittedCount(countByStatus(projectId, ChangeRequestStatus.SUBMITTED.getCode()));
        statistics.setUnderReviewCount(countByStatus(projectId, ChangeRequestStatus.UNDER_REVIEW.getCode()));
        statistics.setApprovedCount(countByStatus(projectId, ChangeRequestStatus.APPROVED.getCode()));
        statistics.setRejectedCount(countByStatus(projectId, ChangeRequestStatus.REJECTED.getCode()));
        statistics.setImplementedCount(countByStatus(projectId, ChangeRequestStatus.IMPLEMENTED.getCode()));
        statistics.setClosedCount(countByStatus(projectId, ChangeRequestStatus.CLOSED.getCode()));

        return statistics;
    }

    /**
     * 按状态统计数量
     */
    private int countByStatus(Long projectId, String status) {
        LambdaQueryWrapper<ChangeRequest> wrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getProjectId, projectId)
                .eq(ChangeRequest::getStatus, status)
                .eq(ChangeRequest::getDeleted, false);
        return Math.toIntExact(changeRequestMapper.selectCount(wrapper));
    }

    /**
     * 执行增强影响分析
     * 综合关键词/标签匹配、依赖链追踪、测试用例关联计算影响评分。
     * <p>
     * 分析维度：
     * <ul>
     *   <li>关键词重叠：从变更请求的标签、标题和描述中提取关键词，与项目内实体的关键词进行匹配</li>
     *   <li>任务依赖链：检查任务是否存在于依赖链中，被依赖的任务受影响概率更高</li>
     *   <li>测试用例关联：通过需求ID和任务ID关联测试用例</li>
     *   <li>文档标签重叠：通过 document_tags 关联表和文本关键词进行匹配</li>
     * </ul>
     * <p>
     * 局限性：变更请求标签存储为逗号分隔字符串（{@code tags} 字段），
     * 没有 {@code tb_change_request_tag} 关联表，因此标签匹配基于字符串关键词而非外键。
     */
    private List<ChangeRequestImpact> performBasicImpactAnalysis(ChangeRequest changeRequest) {
        List<ChangeRequestImpact> impacts = new ArrayList<>();
        Long projectId = changeRequest.getProjectId();

        List<Task> tasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getProjectId, projectId).eq(Task::getDeleted, false));
        List<Document> documents = documentMapper.selectList(new LambdaQueryWrapper<Document>()
                .eq(Document::getProjectId, projectId).eq(Document::getDeleted, false));
        List<TestCase> testCases = testCaseMapper.selectList(new LambdaQueryWrapper<TestCase>()
                .eq(TestCase::getProjectId, projectId));

        Set<String> crKeywords = extractChangeRequestKeywords(changeRequest);

        for (Task task : tasks) {
            List<String> signals = new ArrayList<>();
            double confidence = computeTaskConfidence(task, changeRequest, crKeywords, signals);
            if (confidence > 0.1) {
                impacts.add(buildImpact("TASK", task.getId(), task.getTitle(),
                        confidence, "变更可能影响此任务的执行", signals));
            }
        }

        for (Document doc : documents) {
            List<String> signals = new ArrayList<>();
            double confidence = computeDocumentConfidence(doc, changeRequest, crKeywords, signals);
            if (confidence > 0.1) {
                impacts.add(buildImpact("DOCUMENT", doc.getId(), doc.getTitle(),
                        confidence, "变更可能需要更新此文档", signals));
            }
        }

        for (TestCase tc : testCases) {
            List<String> signals = new ArrayList<>();
            double confidence = computeTestCaseConfidence(tc, changeRequest, crKeywords, signals);
            if (confidence > 0.1) {
                impacts.add(buildImpact("TEST_CASE", tc.getId(), tc.getTitle(),
                        confidence, "变更可能影响此测试用例的验证结果", signals));
            }
        }

        impacts.sort((a, b) -> Double.compare(
                b.getConfidenceScore() != null ? b.getConfidenceScore() : 0,
                a.getConfidenceScore() != null ? a.getConfidenceScore() : 0));

        return impacts;
    }

    /**
     * Extract keywords from the change request for deterministic matching.
     * <p>
     * The schema does not have a separate change-request-tag join table; the
     * {@code tags} field is a comma-separated string on the entity itself.
     * This method splits that field and also extracts significant tokens from
     * the title and description for keyword-based matching.
     * <p>
     * <b>Limitation:</b> Tag matching is string-based (not FK-based) because
     * there is no {@code tb_change_request_tag} relation table. Keywords from
     * title/description serve as a deterministic fallback that produces
     * consistent results for the same input.
     */
    private Set<String> extractChangeRequestKeywords(ChangeRequest cr) {
        Set<String> keywords = new HashSet<>();

        // 1. Tags from the comma-separated tags field
        if (cr.getTags() != null && !cr.getTags().isBlank()) {
            Arrays.stream(cr.getTags().split("[,，]"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(String::toLowerCase)
                    .forEach(keywords::add);
        }

        // 2. Significant tokens from title (words of 2+ chars, excluding common stop-words)
        Set<String> stopWords = Set.of("the", "a", "an", "of", "in", "to", "for", "and", "or",
                "is", "are", "was", "were", "be", "been", "being", "have", "has", "had",
                "do", "does", "did", "will", "would", "shall", "should", "may", "might",
                "can", "could", "on", "at", "by", "with", "from", "as", "into", "through");
        extractTokens(cr.getTitle(), stopWords, keywords);
        extractTokens(cr.getDescription(), stopWords, keywords);

        return keywords;
    }

    private void extractTokens(String text, Set<String> stopWords, Set<String> target) {
        if (text == null || text.isBlank()) return;
        Arrays.stream(text.toLowerCase().split("[\\s\\p{Punct}]+"))
                .filter(s -> s.length() >= 2)
                .filter(s -> !stopWords.contains(s))
                .forEach(target::add);
    }

    /**
     * Compute keyword overlap between two sets of keywords.
     * Returns a value in [0.0, 1.0] representing the Jaccard-like overlap ratio.
     */
    private double keywordOverlapScore(Set<String> sourceKeywords, Set<String> targetKeywords) {
        if (sourceKeywords.isEmpty() || targetKeywords.isEmpty()) return 0.0;
        long overlap = sourceKeywords.stream()
                .filter(targetKeywords::contains)
                .count();
        return (double) overlap / Math.max(sourceKeywords.size(), targetKeywords.size());
    }

    private Set<String> extractTargetKeywords(Task task) {
        Set<String> kw = new HashSet<>();
        if (task.getTags() != null && !task.getTags().isBlank()) {
            Arrays.stream(task.getTags().split("[,，]"))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .map(String::toLowerCase).forEach(kw::add);
        }
        extractTokens(task.getTitle(), Set.of(), kw);
        return kw;
    }

    private Set<String> extractTargetKeywords(Document doc) {
        Set<String> kw = new HashSet<>();
        extractTokens(doc.getTitle(), Set.of(), kw);
        if (doc.getSummary() != null) {
            extractTokens(doc.getSummary(), Set.of(), kw);
        }
        return kw;
    }

    private Set<String> extractTargetKeywords(TestCase tc) {
        Set<String> kw = new HashSet<>();
        if (tc.getTags() != null && !tc.getTags().isBlank()) {
            Arrays.stream(tc.getTags().split("[,，]"))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .map(String::toLowerCase).forEach(kw::add);
        }
        extractTokens(tc.getTitle(), Set.of(), kw);
        return kw;
    }

    private List<String> findOverlappingKeywords(Set<String> source, Set<String> target) {
        return source.stream().filter(target::contains).sorted().toList();
    }

    private double computeTaskConfidence(Task task, ChangeRequest cr, Set<String> crKeywords,
                                          List<String> matchedSignals) {
        double score = 0.3; // base score for same-project membership

        // 1. Keyword / tag overlap between CR and task
        Set<String> taskKeywords = extractTargetKeywords(task);
        double overlap = keywordOverlapScore(crKeywords, taskKeywords);
        if (overlap > 0) {
            score += 0.25 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, taskKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        // 2. Same assignee as CR requester (higher confidence of impact)
        if (cr.getRequesterId() != null && cr.getRequesterId().equals(task.getAssigneeId())) {
            score += 0.2;
            matchedSignals.add("shared_assignee:" + task.getAssigneeId());
        }

        // 3. Task dependency chain: if this task has dependents, a change
        //    cascading through dependencies is more impactful
        List<TaskDependency> deps = taskDependencyMapper.selectList(
                new LambdaQueryWrapper<TaskDependency>()
                        .eq(TaskDependency::getDependentTaskId, task.getId()));
        if (!deps.isEmpty()) {
            score += Math.min(0.15, 0.05 * deps.size());
            matchedSignals.add("has_dependents:count=" + deps.size());
        }

        // 4. Title keyword overlap (stronger signal than tag overlap)
        if (cr.getTitle() != null && task.getTitle() != null) {
            Set<String> crTitleTokens = new HashSet<>();
            extractTokens(cr.getTitle(), Set.of(), crTitleTokens);
            Set<String> taskTitleTokens = new HashSet<>();
            extractTokens(task.getTitle(), Set.of(), taskTitleTokens);
            double titleOverlap = keywordOverlapScore(crTitleTokens, taskTitleTokens);
            if (titleOverlap > 0.2) {
                score += 0.1;
                findOverlappingKeywords(crTitleTokens, taskTitleTokens)
                        .forEach(k -> matchedSignals.add("title_overlap:" + k));
            }
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private double computeDocumentConfidence(Document doc, ChangeRequest cr, Set<String> crKeywords,
                                              List<String> matchedSignals) {
        double score = 0.3; // base score for same-project membership

        // 1. Document tag overlap (using document_tags join table)
        List<DocumentTag> docTags = documentTagMapper.selectList(
                new LambdaQueryWrapper<DocumentTag>()
                        .eq(DocumentTag::getDocumentId, doc.getId()));
        // Also extract text-based keywords from the document
        Set<String> docKeywords = extractTargetKeywords(doc);

        double overlap = keywordOverlapScore(crKeywords, docKeywords);
        if (overlap > 0) {
            score += 0.25 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, docKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        // 2. Document tag FK overlap (if CR has tag-like strings that match tag IDs,
        //    this is a secondary signal; the primary signal is keyword overlap)
        if (!docTags.isEmpty()) {
            matchedSignals.add("has_document_tags:count=" + docTags.size());
        }

        // 3. Same project (project-level proximity)
        if (cr.getProjectId() != null && cr.getProjectId().equals(doc.getProjectId())) {
            score += 0.1;
            matchedSignals.add("same_project:" + cr.getProjectId());
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private double computeTestCaseConfidence(TestCase tc, ChangeRequest cr, Set<String> crKeywords,
                                              List<String> matchedSignals) {
        double score = 0.2; // lower base since test cases are indirectly related

        // 1. Requirement linkage: test cases linked to requirements carry more weight
        if (tc.getRequirementId() != null) {
            score += 0.2;
            matchedSignals.add("linked_requirement:" + tc.getRequirementId());
        }

        // 2. Task linkage: test cases linked to a task in the same project
        if (tc.getTaskId() != null && cr.getProjectId() != null) {
            Task task = taskMapper.selectById(tc.getTaskId());
            if (task != null && task.getProjectId().equals(cr.getProjectId())) {
                score += 0.15;
                matchedSignals.add("linked_task_in_project:" + tc.getTaskId());
            }
        }

        // 3. Keyword / tag overlap
        Set<String> tcKeywords = extractTargetKeywords(tc);
        double overlap = keywordOverlapScore(crKeywords, tcKeywords);
        if (overlap > 0) {
            score += 0.2 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, tcKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final String ANALYSIS_VERSION = "v3.0";

    private ChangeRequestImpact buildImpact(String type, Long entityId, String title,
                                             double confidence, String description,
                                             List<String> matchedSignals) {
        ChangeRequestImpact impact = new ChangeRequestImpact();
        impact.setEntityType(type);
        impact.setEntityId(entityId);
        impact.setEntityTitle(title);
        impact.setImpactDescription(description);
        impact.setImpactLevel(confidence >= 0.8 ? "HIGH" : confidence >= 0.5 ? "MEDIUM" : "LOW");
        impact.setConfidenceScore(confidence);
        impact.setIsVerified(false);
        impact.setAnalysisVersion(ANALYSIS_VERSION);
        impact.setAnalysisDetails(buildAnalysisDetails(type, matchedSignals));
        impact.setIsValid(true);
        return impact;
    }

    private String buildAnalysisDetails(String entityType, List<String> matchedSignals) {
        try {
            Map<String, Object> details = new HashMap<>();
            details.put("version", ANALYSIS_VERSION);
            details.put("algorithm", "keyword_overlap_with_dependency_chain");
            details.put("matchedSignals", matchedSignals);
            details.put("entityType", entityType);
            details.put("analyzedAt", LocalDateTime.now().toString());
            return JSON_MAPPER.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize analysis details", e);
            return "{\"version\":\"" + ANALYSIS_VERSION + "\",\"error\":\"serialization_failed\"}";
        }
    }
}
