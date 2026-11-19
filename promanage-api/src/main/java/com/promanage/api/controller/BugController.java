package com.promanage.api.controller;

import java.util.Locale;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.BugStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IBugService;
import com.promanage.service.IProjectService;
import com.promanage.service.IUserService;
import com.promanage.service.entity.Bug;
import com.promanage.service.entity.BugActivity;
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

    private final IBugService bugService;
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
            @RequestParam final Long projectId,
            @RequestParam(required = false) Long moduleId,
            @RequestParam(required = false) final String severity,
            @RequestParam(required = false) final String priority,
            @RequestParam(required = false) final String status,
            @RequestParam(required = false) final Long assigneeId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer pageSize,
            @RequestParam(required = false) final String keyword) {

        log.info("获取缺陷列表: projectId={}, status={}, page={}, pageSize={}", projectId, status, page, pageSize);

        final Long userId = currentUserId();
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        assertProjectMember(projectId, userId);

        final PageResult<Bug> bugPage = bugService.listBugsFiltered(
                projectId, keyword, assigneeId,
                status != null ? toStatusCode(status) : null,
                severity != null ? toSeverityCode(severity) : null,
                priority != null ? toPriorityCode(priority) : null,
                page, pageSize);

        final List<BugCompat> filtered = bugPage.getList().stream().map(this::toCompat).collect(Collectors.toList());
        final PageResult<BugCompat> result = PageResult.of(filtered, bugPage.getTotal(), page, pageSize);
        return Result.success(result);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取缺陷详情")
    public Result<BugCompat> getBug(@PathVariable final Long id) {
        log.info("获取缺陷详情: id={}", id);
        final Bug bug = bugService.getBugById(id);
        assertProjectMember(bug.getProjectId(), currentUserId());
        final List<BugActivity> activities = listActivities(id);
        return Result.success(toCompat(bug, activities));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "创建缺陷")
    public Result<BugCompat> createBug(@RequestBody final BugCompat request) {
        log.info("创建缺陷: title={}", request.getTitle());
        final Long currentUserId = currentUserId();
        final Long projectId = request.getProjectId();
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        assertProjectMember(projectId, currentUserId);

        final Bug bug = new Bug();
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
        bugService.createBug(bug, currentUserId);

        // 兼容前端契约：返回时补一条虚拟的创建活动用于状态历史展示
        final BugActivity created = new BugActivity();
        created.setBugId(bug.getId());
        created.setAction("STATUS_CHANGE");
        created.setToValue(BugStatus.OPEN.getApiValue());
        created.setComment("创建缺陷");
        created.setActorId(currentUserId);
        return Result.success(toCompat(bug, List.of(created)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更新缺陷")
    public Result<BugCompat> updateBug(@PathVariable final Long id, @RequestBody final BugCompat request) {
        log.info("更新缺陷: id={}", id);
        final Bug existing = bugService.getBugById(id);
        assertProjectMember(existing.getProjectId(), currentUserId());

        final Bug update = new Bug();
        if (request.getTitle() != null) {
            update.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            update.setDescription(request.getDescription());
        }
        if (request.getSeverity() != null) {
            update.setSeverity(toSeverityCode(request.getSeverity()));
        }
        if (request.getPriority() != null) {
            update.setPriority(toPriorityCode(request.getPriority()));
        }
        if (request.getStepsToReproduce() != null) {
            update.setStepsToReproduce(toStepsText(request.getStepsToReproduce()));
        }
        if (request.getExpectedBehavior() != null) {
            update.setExpectedResult(request.getExpectedBehavior());
        }
        if (request.getActualBehavior() != null) {
            update.setActualResult(request.getActualBehavior());
        }
        if (request.getAssignee() != null && request.getAssignee().getId() != null) {
            update.setAssigneeId(request.getAssignee().getId());
        }

        final Bug updated = bugService.updateBug(id, update, currentUserId());
        return Result.success(toCompat(updated));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更改缺陷状态")
    public Result<BugCompat> updateBugStatus(@PathVariable final Long id, @RequestBody final StatusUpdateRequest request) {
        log.info("更改缺陷状态: id={}, targetStatus={}", id, request.getStatus());
        final Long currentUserId = currentUserId();

        final Bug existing = bugService.getBugById(id);
        assertProjectMember(existing.getProjectId(), currentUserId);

        // 状态转换 + 状态机校验 + 活动记录统一由 Service 处理（非法转移抛 BusinessException）
        final Integer targetCode = toStatusCode(request.getStatus());
        final Bug bug = bugService.updateBugStatus(id, targetCode, currentUserId);

        return Result.success(toCompat(bug, listActivities(bug.getId())));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "删除缺陷")
    public Result<Void> deleteBug(@PathVariable final Long id) {
        log.info("删除缺陷: id={}", id);
        final Bug bug = bugService.getBugById(id);
        assertProjectMember(bug.getProjectId(), currentUserId());
        bugService.deleteBug(id, currentUserId());
        return Result.success();
    }

    @PostMapping("/batch-delete")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "批量删除缺陷")
    public Result<Void> batchDeleteBugs(@RequestBody final BatchDeleteRequest request) {
        log.info("批量删除缺陷");
        final Long userId = currentUserId();
        if (request.getIds() != null) {
            for (final Long id : request.getIds()) {
                final Bug bug = bugService.getBugById(id);
                assertProjectMember(bug.getProjectId(), userId);
            }
            bugService.batchDeleteBugs(request.getIds(), userId);
        }
        return Result.success();
    }

    // --- 评论子资源接口（评论存储为 BugActivity，action=COMMENT）---

    @GetMapping("/{bugId}/comments")
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取缺陷的评论列表")
    public Result<List<BugCommentCompat>> getBugComments(@PathVariable final Long bugId) {
        log.info("获取缺陷 {} 的评论列表", bugId);
        final Long userId = currentUserId();
        final Bug bug = bugService.getBugById(bugId);
        assertProjectMember(bug.getProjectId(), userId);
        final List<BugActivity> comments = bugService.listBugComments(bugId);
        return Result.success(comments.stream().map(this::toCommentCompat).collect(Collectors.toList()));
    }

    @PostMapping("/{bugId}/comments")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "发表评论")
    public Result<BugCommentCompat> addBugComment(@PathVariable final Long bugId, @RequestBody final CommentCreateRequest request) {
        log.info("发表评论到缺陷 {}: {}", bugId, request.getContent());
        final Long currentUserId = currentUserId();
        final Bug bug = bugService.getBugById(bugId);
        assertProjectMember(bug.getProjectId(), currentUserId);

        final BugActivity comment = bugService.addBugComment(bugId, request.getContent(), currentUserId);

        return Result.success(toCommentCompat(comment));
    }

    @DeleteMapping("/{bugId}/comments/{commentId}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "删除评论")
    public Result<Void> deleteBugComment(@PathVariable final Long bugId, @PathVariable final Long commentId) {
        log.info("删除缺陷 {} 的评论 {}", bugId, commentId);
        final Long userId = currentUserId();
        final Bug bug = bugService.getBugById(bugId);
        assertProjectMember(bug.getProjectId(), userId);
        bugService.deleteBugComment(commentId);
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
    /**
     * ABAC 核心：校验当前用户是否为指定项目的成员。
     * 非成员抛 {@link BusinessException}({@link ResultCode#NOT_PROJECT_MEMBER})，映射为 HTTP 403。
     */
    private void assertProjectMember(final Long projectId, final Long userId) {
        if (projectId == null || !projectService.isMember(projectId, userId)) {
            throw new BusinessException(ResultCode.NOT_PROJECT_MEMBER);
        }
    }

    // ===== 转换辅助 =====

    private BugCompat toCompat(final Bug bug) {
        return toCompat(bug, null);
    }

    private BugCompat toCompat(final Bug bug, final List<BugActivity> activities) {
        final BugCompat dto = new BugCompat();
        dto.setId(bug.getId());
        dto.setTitle(bug.getTitle());
        dto.setDescription(bug.getDescription());
        dto.setSeverity(CODE_TO_SEVERITY.getOrDefault(bug.getSeverity(), "MAJOR"));
        dto.setPriority(CODE_TO_PRIORITY.getOrDefault(bug.getPriority(), "MEDIUM"));
        final BugStatus st = BugStatus.fromCode(bug.getStatus());
        dto.setStatus(st != null ? st.getApiValue() : BugStatus.OPEN.getApiValue());
        dto.setProjectId(bug.getProjectId());
        dto.setStepsToReproduce(parseStepsText(bug.getStepsToReproduce()));
        dto.setExpectedBehavior(bug.getExpectedResult());
        dto.setActualBehavior(bug.getActualResult());

        if (bug.getReporterId() != null) {
            final BugCompat.UserInfo reporter = new BugCompat.UserInfo();
            reporter.setId(bug.getReporterId());
            dto.setReporter(reporter);
        }
        if (bug.getAssigneeId() != null) {
            final BugCompat.UserInfo assignee = new BugCompat.UserInfo();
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

    private BugCommentCompat toCommentCompat(final BugActivity activity) {
        final BugCommentCompat comment = new BugCommentCompat();
        comment.setId(activity.getId());
        comment.setBugId(activity.getBugId());
        comment.setContent(activity.getComment());
        if (activity.getActorId() != null) {
            final BugCompat.UserInfo author = new BugCompat.UserInfo();
            author.setId(activity.getActorId());
            comment.setAuthor(author);
        }
        comment.setCreatedAt(activity.getCreatedAt() != null ? activity.getCreatedAt().toString() : null);
        comment.setUpdatedAt(activity.getCreatedAt() != null ? activity.getCreatedAt().toString() : null);
        return comment;
    }

    private BugCompat.StatusHistoryInfo toStatusHistory(final BugActivity activity) {
        final BugCompat.StatusHistoryInfo hist = new BugCompat.StatusHistoryInfo();
        hist.setStatus(activity.getToValue());
        hist.setChangedBy(activity.getActorId() != null ? activity.getActorId().toString() : null);
        hist.setChangedAt(activity.getCreatedAt() != null ? activity.getCreatedAt().toString() : null);
        hist.setComment(activity.getComment());
        return hist;
    }

    private List<BugActivity> listActivities(final Long bugId) {
        return bugService.listBugActivities(bugId);
    }

    private Integer toStatusCode(final String status) {
        return BugStatus.fromApiValue(status).getCode();
    }

    private Integer toSeverityCode(final String severity) {
        return SEVERITY_TO_CODE.getOrDefault(severity != null ? severity.toUpperCase(Locale.ROOT) : null, 3);
    }

    private Integer toPriorityCode(final String priority) {
        return PRIORITY_TO_CODE.getOrDefault(priority != null ? priority.toUpperCase(Locale.ROOT) : null, 2);
    }

    /** 复现步骤：List<String> ↔ text（换行分隔） */
    private String toStepsText(final List<String> steps) {
        if (steps == null || steps.isEmpty()) {
            return null;
        }
        return String.join("\n", steps);
    }

    private List<String> parseStepsText(final String text) {
        if (text == null || text.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(text.split("\n"))
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }
}
