package com.promanage.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.enums.BugStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectService;
import com.promanage.service.IUserService;
import com.promanage.service.entity.Bug;
import com.promanage.service.entity.BugActivity;
import com.promanage.service.mapper.BugActivityMapper;
import com.promanage.service.mapper.BugMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 缺陷管理（M1-08：已接真实持久化，去除内存 mock）。
 * <p>
 * 保留 {@link BugCompat} / {@link BugCommentCompat} DTO 契约以兼容前端
 *（String 严重度/优先级/状态字符串），内部 entity 用 Integer，由 toCompat 做转换。
 * 状态流转通过 {@link BugStatus#requireTransitionTo(BugStatus)} 强校验。
 * 评论与状态历史持久化到 {@code tb_bug_activity}（action=COMMENT / STATUS_CHANGE）。
 * </p>
 * <p>
 * M2-03c：补充 ABAC（项目成员校验）。每个端点在执行前通过
 * {@link IProjectService#isMember(Long, Long)} 校验当前用户是否为缺陷所属项目的成员，
 * 越权访问抛 {@link BusinessException}({@link ResultCode#NOT_PROJECT_MEMBER})（HTTP 403）。
 * 同时修复租户隔离缺陷：所有 {@code organizationId} 不再硬编码 1L，改由当前用户解析；
 * 创建缺陷时 {@code projectId} 为必填，不再默认 1L。
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/test/bugs")
@RequiredArgsConstructor
@Tag(name = "缺陷管理", description = "缺陷管理接口")
public class BugController {

    private final BugMapper bugMapper;
    private final BugActivityMapper bugActivityMapper;
    private final IProjectService projectService;
    private final IUserService userService;

    /** 严重程度映射：String(前端契约) ↔ Integer(entity)。BLOCKER/CRITICAL 均归 4。 */
    private static final Map<String, Integer> SEVERITY_TO_CODE = Map.of(
            "BLOCKER", 4, "CRITICAL", 4, "MAJOR", 3, "MINOR", 2, "TRIVIAL", 1);
    private static final Map<Integer, String> CODE_TO_SEVERITY = Map.of(
            4, "CRITICAL", 3, "MAJOR", 2, "MINOR", 1, "TRIVIAL");

    /** 优先级映射：String(前端契约) ↔ Integer(entity)。 */
    private static final Map<String, Integer> PRIORITY_TO_CODE = Map.of(
            "URGENT", 4, "HIGH", 3, "MEDIUM", 2, "LOW", 1);
    private static final Map<Integer, String> CODE_TO_PRIORITY = Map.of(
            4, "URGENT", 3, "HIGH", 2, "MEDIUM", 1, "LOW");

    @Data
    public static class BugCompat {
        private Long id;
        private String title;
        private String description;
        private String severity; // BLOCKER, CRITICAL, MAJOR, MINOR, TRIVIAL
        private String priority; // LOW, MEDIUM, HIGH, URGENT
        private String status; // OPEN, IN_PROGRESS, RESOLVED, CLOSED, REOPENED
        private Long projectId;
        private String projectName;
        private Long moduleId;
        private String moduleName;
        private String environment;
        private List<String> stepsToReproduce;
        private String expectedBehavior;
        private String actualBehavior;
        private List<AttachmentInfo> attachments;
        private UserInfo assignee;
        private UserInfo reporter;
        private List<Long> linkedTestCases;
        private List<String> tags;
        private List<BugCommentCompat> comments;
        private List<StatusHistoryInfo> statusHistory;
        private String createdAt;
        private String updatedAt;
        private String resolvedAt;
        private String closedAt;

        @Data
        public static class AttachmentInfo {
            private Long id;
            private String name;
            private String url;
            private Long size;
        }

        @Data
        public static class UserInfo {
            private Long id;
            private String name;
            private String avatar;
        }

        @Data
        public static class StatusHistoryInfo {
            private String status;
            private String changedBy;
            private String changedAt;
            private String comment;
        }
    }

    @Data
    public static class BugCommentCompat {
        private Long id;
        private Long bugId;
        private String content;
        private BugCompat.UserInfo author;
        private List<BugCompat.AttachmentInfo> attachments;
        private String createdAt;
        private String updatedAt;
    }

    @Data
    public static class StatusUpdateRequest {
        private String status;
        private String comment;
    }

    @Data
    public static class CommentCreateRequest {
        private String content;
    }

    @Data
    public static class BatchDeleteRequest {
        private List<Long> ids;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取缺陷列表")
    public Result<PageResult<BugCompat>> getBugs(
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) Long moduleId,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String keyword) {

        log.info("获取缺陷列表: projectId={}, status={}, page={}, pageSize={}", projectId, status, page, pageSize);

        Long userId = currentUserId();
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        assertProjectMember(projectId, userId);

        LambdaQueryWrapper<Bug> wrapper = new LambdaQueryWrapper<Bug>()
                .eq(projectId != null, Bug::getProjectId, projectId)
                .eq(status != null, Bug::getStatus, toStatusCode(status))
                .eq(severity != null, Bug::getSeverity, toSeverityCode(severity))
                .eq(priority != null, Bug::getPriority, toPriorityCode(priority))
                .eq(assigneeId != null, Bug::getAssigneeId, assigneeId);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword;
            wrapper.and(w -> w.like(Bug::getTitle, kw).or().like(Bug::getDescription, kw));
        }
        wrapper.orderByDesc(Bug::getId);

        List<Bug> bugs = bugMapper.selectList(wrapper);
        List<BugCompat> filtered = bugs.stream().map(this::toCompat).collect(Collectors.toList());

        int total = filtered.size();
        int fromIndex = Math.min((page - 1) * pageSize, total);
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<BugCompat> pageData = fromIndex >= toIndex ? Collections.emptyList() : filtered.subList(fromIndex, toIndex);

        PageResult<BugCompat> result = PageResult.of(pageData, (long) total, page, pageSize);
        return Result.success(result);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取缺陷详情")
    public Result<BugCompat> getBug(@PathVariable Long id) {
        log.info("获取缺陷详情: id={}", id);
        Bug bug = bugMapper.selectById(id);
        if (bug == null) {
            throw new BusinessException("缺陷不存在");
        }
        assertProjectMember(bug.getProjectId(), currentUserId());
        List<BugActivity> activities = listActivities(id);
        return Result.success(toCompat(bug, activities));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "创建缺陷")
    public Result<BugCompat> createBug(@RequestBody BugCompat request) {
        log.info("创建缺陷: title={}", request.getTitle());
        Long currentUserId = currentUserId();
        Long projectId = request.getProjectId();
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        assertProjectMember(projectId, currentUserId);
        Long orgId = currentOrgId(currentUserId);

        Bug bug = new Bug();
        bug.setTitle(request.getTitle());
        bug.setDescription(request.getDescription());
        bug.setSeverity(toSeverityCode(request.getSeverity() != null ? request.getSeverity() : "MAJOR"));
        bug.setPriority(toPriorityCode(request.getPriority() != null ? request.getPriority() : "MEDIUM"));
        bug.setStatus(BugStatus.OPEN.getCode());
        bug.setProjectId(projectId);
        bug.setStepsToReproduce(toStepsText(request.getStepsToReproduce()));
        bug.setExpectedResult(request.getExpectedBehavior());
        bug.setActualResult(request.getActualBehavior());
        bug.setReporterId(currentUserId);
        if (request.getAssignee() != null && request.getAssignee().getId() != null) {
            bug.setAssigneeId(request.getAssignee().getId());
        } else {
            bug.setAssigneeId(currentUserId);
        }
        bug.setOrganizationId(orgId);

        bugMapper.insert(bug);

        // 记录初始状态变更（OPEN）
        BugActivity created = new BugActivity();
        created.setBugId(bug.getId());
        created.setAction("STATUS_CHANGE");
        created.setToValue(BugStatus.OPEN.getApiValue());
        created.setComment("创建缺陷");
        created.setActorId(currentUserId);
        created.setOrganizationId(orgId);
        created.setCreatedAt(LocalDateTime.now());
        bugActivityMapper.insert(created);

        return Result.success(toCompat(bug, List.of(created)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更新缺陷")
    public Result<BugCompat> updateBug(@PathVariable Long id, @RequestBody BugCompat request) {
        log.info("更新缺陷: id={}", id);
        Bug bug = bugMapper.selectById(id);
        if (bug == null) {
            throw new BusinessException("缺陷不存在");
        }
        assertProjectMember(bug.getProjectId(), currentUserId());

        if (request.getTitle() != null) bug.setTitle(request.getTitle());
        if (request.getDescription() != null) bug.setDescription(request.getDescription());
        if (request.getSeverity() != null) bug.setSeverity(toSeverityCode(request.getSeverity()));
        if (request.getPriority() != null) bug.setPriority(toPriorityCode(request.getPriority()));
        if (request.getStepsToReproduce() != null) bug.setStepsToReproduce(toStepsText(request.getStepsToReproduce()));
        if (request.getExpectedBehavior() != null) bug.setExpectedResult(request.getExpectedBehavior());
        if (request.getActualBehavior() != null) bug.setActualResult(request.getActualBehavior());
        if (request.getAssignee() != null && request.getAssignee().getId() != null) {
            bug.setAssigneeId(request.getAssignee().getId());
        }

        bugMapper.updateById(bug);
        return Result.success(toCompat(bug));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更改缺陷状态")
    public Result<BugCompat> updateBugStatus(@PathVariable Long id, @RequestBody StatusUpdateRequest request) {
        log.info("更改缺陷状态: id={}, targetStatus={}", id, request.getStatus());
        Long currentUserId = currentUserId();

        Bug bug = bugMapper.selectById(id);
        if (bug == null) {
            throw new BusinessException("缺陷不存在");
        }
        assertProjectMember(bug.getProjectId(), currentUserId);

        // 状态机校验：非法转移抛 BusinessException
        BugStatus current = BugStatus.fromCode(bug.getStatus());
        if (current == null) {
            throw new BusinessException("当前缺陷状态异常: " + bug.getStatus());
        }
        BugStatus target = BugStatus.fromApiValue(request.getStatus());
        current.requireTransitionTo(target); // throws on illegal transition

        bug.setStatus(target.getCode());
        bugMapper.updateById(bug);

        // 记录状态变更历史
        BugActivity change = new BugActivity();
        change.setBugId(bug.getId());
        change.setAction("STATUS_CHANGE");
        change.setFromValue(current.getApiValue());
        change.setToValue(target.getApiValue());
        change.setComment(request.getComment() != null ? request.getComment() : "修改状态");
        change.setActorId(currentUserId);
        change.setOrganizationId(currentOrgId(currentUserId));
        change.setCreatedAt(LocalDateTime.now());
        bugActivityMapper.insert(change);

        return Result.success(toCompat(bug, listActivities(bug.getId())));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "删除缺陷")
    public Result<Void> deleteBug(@PathVariable Long id) {
        log.info("删除缺陷: id={}", id);
        Bug bug = bugMapper.selectById(id);
        if (bug == null) {
            throw new BusinessException("缺陷不存在");
        }
        assertProjectMember(bug.getProjectId(), currentUserId());
        bugMapper.deleteById(id);
        return Result.success();
    }

    @PostMapping("/batch-delete")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "批量删除缺陷")
    public Result<Void> batchDeleteBugs(@RequestBody BatchDeleteRequest request) {
        log.info("批量删除缺陷");
        Long userId = currentUserId();
        if (request.getIds() != null) {
            for (Long id : request.getIds()) {
                Bug bug = bugMapper.selectById(id);
                if (bug == null) {
                    throw new BusinessException("缺陷不存在: " + id);
                }
                assertProjectMember(bug.getProjectId(), userId);
                bugMapper.deleteById(id);
            }
        }
        return Result.success();
    }

    // --- 评论子资源接口（评论存储为 BugActivity，action=COMMENT）---

    @GetMapping("/{bugId}/comments")
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取缺陷的评论列表")
    public Result<List<BugCommentCompat>> getBugComments(@PathVariable Long bugId) {
        log.info("获取缺陷 {} 的评论列表", bugId);
        Long userId = currentUserId();
        Bug bug = requireBug(bugId);
        assertProjectMember(bug.getProjectId(), userId);
        List<BugActivity> comments = bugActivityMapper.selectList(
                new LambdaQueryWrapper<BugActivity>()
                        .eq(BugActivity::getBugId, bugId)
                        .eq(BugActivity::getAction, "COMMENT")
                        .orderByAsc(BugActivity::getCreatedAt));
        return Result.success(comments.stream().map(this::toCommentCompat).collect(Collectors.toList()));
    }

    @PostMapping("/{bugId}/comments")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "发表评论")
    public Result<BugCommentCompat> addBugComment(@PathVariable Long bugId, @RequestBody CommentCreateRequest request) {
        log.info("发表评论到缺陷 {}: {}", bugId, request.getContent());
        Long currentUserId = currentUserId();
        Bug bug = requireBug(bugId);
        assertProjectMember(bug.getProjectId(), currentUserId);

        BugActivity comment = new BugActivity();
        comment.setBugId(bugId);
        comment.setAction("COMMENT");
        comment.setComment(request.getContent());
        comment.setActorId(currentUserId);
        comment.setOrganizationId(currentOrgId(currentUserId));
        comment.setCreatedAt(LocalDateTime.now());
        bugActivityMapper.insert(comment);

        return Result.success(toCommentCompat(comment));
    }

    @DeleteMapping("/{bugId}/comments/{commentId}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "删除评论")
    public Result<Void> deleteBugComment(@PathVariable Long bugId, @PathVariable Long commentId) {
        log.info("删除缺陷 {} 的评论 {}", bugId, commentId);
        Long userId = currentUserId();
        Bug bug = requireBug(bugId);
        assertProjectMember(bug.getProjectId(), userId);
        bugActivityMapper.deleteById(commentId);
        return Result.success();
    }

    // ===== ABAC / 身份辅助（M2-03c）=====

    /**
     * 获取当前登录用户ID，未登录则抛 BusinessException。
     *（不再回退到 1L，避免越权写默认用户数据。）
     */
    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
    }

    /**
     * 解析当前用户所属组织ID，用于写入实体的 organizationId（租户隔离）。
     * 参照 AnalyticsController：取不到时回退到 1L（默认组织）。
     */
    private Long currentOrgId(Long userId) {
        User user = userService.getById(userId);
        return (user != null && user.getOrganizationId() != null) ? user.getOrganizationId() : 1L;
    }

    /**
     * 加载缺陷，不存在则抛 BusinessException。
     */
    private Bug requireBug(Long bugId) {
        Bug bug = bugMapper.selectById(bugId);
        if (bug == null) {
            throw new BusinessException("缺陷不存在");
        }
        return bug;
    }

    /**
     * ABAC 核心：校验当前用户是否为指定项目的成员。
     * 非成员抛 {@link BusinessException}({@link ResultCode#NOT_PROJECT_MEMBER})，映射为 HTTP 403。
     */
    private void assertProjectMember(Long projectId, Long userId) {
        if (projectId == null || !projectService.isMember(projectId, userId)) {
            throw new BusinessException(ResultCode.NOT_PROJECT_MEMBER);
        }
    }

    // ===== 转换辅助 =====

    private BugCompat toCompat(Bug bug) {
        return toCompat(bug, null);
    }

    private BugCompat toCompat(Bug bug, List<BugActivity> activities) {
        BugCompat dto = new BugCompat();
        dto.setId(bug.getId());
        dto.setTitle(bug.getTitle());
        dto.setDescription(bug.getDescription());
        dto.setSeverity(CODE_TO_SEVERITY.getOrDefault(bug.getSeverity(), "MAJOR"));
        dto.setPriority(CODE_TO_PRIORITY.getOrDefault(bug.getPriority(), "MEDIUM"));
        BugStatus st = BugStatus.fromCode(bug.getStatus());
        dto.setStatus(st != null ? st.getApiValue() : BugStatus.OPEN.getApiValue());
        dto.setProjectId(bug.getProjectId());
        dto.setStepsToReproduce(parseStepsText(bug.getStepsToReproduce()));
        dto.setExpectedBehavior(bug.getExpectedResult());
        dto.setActualBehavior(bug.getActualResult());

        if (bug.getReporterId() != null) {
            BugCompat.UserInfo reporter = new BugCompat.UserInfo();
            reporter.setId(bug.getReporterId());
            dto.setReporter(reporter);
        }
        if (bug.getAssigneeId() != null) {
            BugCompat.UserInfo assignee = new BugCompat.UserInfo();
            assignee.setId(bug.getAssigneeId());
            dto.setAssignee(assignee);
        }

        dto.setCreatedAt(bug.getCreateTime() != null ? bug.getCreateTime().toString() : null);
        dto.setUpdatedAt(bug.getUpdateTime() != null ? bug.getUpdateTime().toString() : null);

        // 由活动记录填充评论与状态历史
        if (activities != null && !activities.isEmpty()) {
            dto.setComments(activities.stream()
                    .filter(a -> "COMMENT".equals(a.getAction()))
                    .map(this::toCommentCompat)
                    .collect(Collectors.toList()));
            dto.setStatusHistory(activities.stream()
                    .filter(a -> "STATUS_CHANGE".equals(a.getAction()))
                    .map(this::toStatusHistory)
                    .collect(Collectors.toList()));
        }
        // 未持久化的展示字段（moduleName/environment/attachments/tags/linkedTestCases）保持 null
        return dto;
    }

    private BugCommentCompat toCommentCompat(BugActivity activity) {
        BugCommentCompat comment = new BugCommentCompat();
        comment.setId(activity.getId());
        comment.setBugId(activity.getBugId());
        comment.setContent(activity.getComment());
        if (activity.getActorId() != null) {
            BugCompat.UserInfo author = new BugCompat.UserInfo();
            author.setId(activity.getActorId());
            comment.setAuthor(author);
        }
        comment.setCreatedAt(activity.getCreatedAt() != null ? activity.getCreatedAt().toString() : null);
        comment.setUpdatedAt(activity.getCreatedAt() != null ? activity.getCreatedAt().toString() : null);
        return comment;
    }

    private BugCompat.StatusHistoryInfo toStatusHistory(BugActivity activity) {
        BugCompat.StatusHistoryInfo hist = new BugCompat.StatusHistoryInfo();
        hist.setStatus(activity.getToValue());
        hist.setChangedBy(activity.getActorId() != null ? activity.getActorId().toString() : null);
        hist.setChangedAt(activity.getCreatedAt() != null ? activity.getCreatedAt().toString() : null);
        hist.setComment(activity.getComment());
        return hist;
    }

    private List<BugActivity> listActivities(Long bugId) {
        return bugActivityMapper.selectList(
                new LambdaQueryWrapper<BugActivity>()
                        .eq(BugActivity::getBugId, bugId)
                        .orderByAsc(BugActivity::getCreatedAt));
    }

    private Integer toStatusCode(String status) {
        return BugStatus.fromApiValue(status).getCode();
    }

    private Integer toSeverityCode(String severity) {
        return SEVERITY_TO_CODE.getOrDefault(severity != null ? severity.toUpperCase() : null, 3);
    }

    private Integer toPriorityCode(String priority) {
        return PRIORITY_TO_CODE.getOrDefault(priority != null ? priority.toUpperCase() : null, 2);
    }

    /** 复现步骤：List<String> ↔ text（换行分隔） */
    private String toStepsText(List<String> steps) {
        if (steps == null || steps.isEmpty()) {
            return null;
        }
        return String.join("\n", steps);
    }

    private List<String> parseStepsText(String text) {
        if (text == null || text.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(text.split("\n"))
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }
}
