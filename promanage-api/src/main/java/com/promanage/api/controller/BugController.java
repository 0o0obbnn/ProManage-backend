package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.result.PageResult;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/test/bugs")
@Tag(name = "缺陷管理", description = "缺陷管理接口(内存态兼容端点)")
public class BugController {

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

    private static final Map<Long, BugCompat> BUGS = new ConcurrentHashMap<>();
    private static final Map<Long, List<BugCommentCompat>> COMMENTS = new ConcurrentHashMap<>();
    private static final AtomicLong BUG_ID_GEN = new AtomicLong(100);
    private static final AtomicLong COMMENT_ID_GEN = new AtomicLong(500);

    static {
        // Prepopulate a mock bug
        BugCompat bug = new BugCompat();
        bug.setId(1L);
        bug.setTitle("联调测试登录状态缓存未清理");
        bug.setDescription("当用户在后台修改密码后，Redis中的User缓存没有被主动逐出，导致用户在旧会话中依然可以使用旧密码生成的Token或缓存的身份进行操作。");
        bug.setSeverity("CRITICAL");
        bug.setPriority("HIGH");
        bug.setStatus("OPEN");
        bug.setProjectId(1L);
        bug.setProjectName("ProManage 核心系统");
        bug.setModuleId(2L);
        bug.setModuleName("权限与认证模块");
        bug.setEnvironment("Staging / H2 Database");
        
        List<String> steps = new ArrayList<>();
        steps.add("1. 使用用户账号登录系统获取Token");
        steps.add("2. 在另一个设备上调用更改密码接口更改密码成功");
        steps.add("3. 使用原Token请求当前用户接口");
        bug.setStepsToReproduce(steps);
        
        bug.setExpectedBehavior("后台密码更改后，旧缓存被逐出，旧Token失效，当前用户接口返回401或提示重新登录。");
        bug.setActualBehavior("当前用户接口依然正常返回，返回旧的缓存信息。");
        bug.setAttachments(new ArrayList<>());
        
        BugCompat.UserInfo reporter = new BugCompat.UserInfo();
        reporter.setId(1L);
        reporter.setName("管理员");
        bug.setReporter(reporter);

        BugCompat.UserInfo assignee = new BugCompat.UserInfo();
        assignee.setId(2L);
        assignee.setName("开发人员");
        bug.setAssignee(assignee);

        List<Long> tcIds = new ArrayList<>();
        tcIds.add(1L);
        bug.setLinkedTestCases(tcIds);

        List<String> tags = new ArrayList<>();
        tags.add("Cache");
        tags.add("Security");
        bug.setTags(tags);

        bug.setCreatedAt("2026-05-26T08:00:00");
        bug.setUpdatedAt("2026-05-26T08:00:00");

        List<BugCompat.StatusHistoryInfo> history = new ArrayList<>();
        BugCompat.StatusHistoryInfo hist = new BugCompat.StatusHistoryInfo();
        hist.setStatus("OPEN");
        hist.setChangedBy("管理员");
        hist.setChangedAt("2026-05-26T08:00:00");
        hist.setComment("初始创建缺陷");
        history.add(hist);
        bug.setStatusHistory(history);

        BUGS.put(bug.getId(), bug);

        // Prepopulate comments
        List<BugCommentCompat> bugComments = new ArrayList<>();
        BugCommentCompat comment = new BugCommentCompat();
        comment.setId(1L);
        comment.setBugId(1L);
        comment.setContent("正在排查UserServiceImpl中的缓存更新切面，可能是evictCacheSpEL表达式解析问题，建议改用编程式注入手动驱逐。");
        comment.setAuthor(reporter);
        comment.setCreatedAt("2026-05-26T08:15:00");
        comment.setUpdatedAt("2026-05-26T08:15:00");
        bugComments.add(comment);
        COMMENTS.put(bug.getId(), bugComments);
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('testcase:list','test:view')")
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

        List<BugCompat> filtered = BUGS.values().stream()
                .filter(b -> projectId == null || b.getProjectId().equals(projectId))
                .filter(b -> moduleId == null || b.getModuleId().equals(moduleId))
                .filter(b -> severity == null || b.getSeverity().equalsIgnoreCase(severity))
                .filter(b -> priority == null || b.getPriority().equalsIgnoreCase(priority))
                .filter(b -> status == null || b.getStatus().equalsIgnoreCase(status))
                .filter(b -> keyword == null || b.getTitle().contains(keyword) || b.getDescription().contains(keyword))
                .collect(Collectors.toList());

        int total = filtered.size();
        int fromIndex = Math.min((page - 1) * pageSize, total);
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<BugCompat> pageData = fromIndex >= toIndex ? Collections.emptyList() : filtered.subList(fromIndex, toIndex);

        PageResult<BugCompat> result = PageResult.of(pageData, (long) total, page, pageSize);
        return Result.success(result);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('testcase:list','test:view')")
    @Operation(summary = "获取缺陷详情")
    public Result<BugCompat> getBug(@PathVariable Long id) {
        log.info("获取缺陷详情: id={}", id);
        BugCompat bug = BUGS.get(id);
        if (bug == null) {
            throw new BusinessException("缺陷不存在");
        }
        // Fill comments
        bug.setComments(COMMENTS.getOrDefault(id, new ArrayList<>()));
        return Result.success(bug);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "创建缺陷")
    public Result<BugCompat> createBug(@RequestBody BugCompat request) {
        log.info("创建缺陷: title={}", request.getTitle());
        Long currentUserId = SecurityUtils.getCurrentUserId().orElse(1L);

        BugCompat bug = new BugCompat();
        bug.setId(BUG_ID_GEN.getAndIncrement());
        bug.setTitle(request.getTitle());
        bug.setDescription(request.getDescription());
        bug.setSeverity(request.getSeverity() != null ? request.getSeverity() : "MAJOR");
        bug.setPriority(request.getPriority() != null ? request.getPriority() : "MEDIUM");
        bug.setStatus("OPEN");
        bug.setProjectId(request.getProjectId() != null ? request.getProjectId() : 1L);
        bug.setProjectName(request.getProjectName() != null ? request.getProjectName() : "ProManage 核心系统");
        bug.setModuleId(request.getModuleId());
        bug.setModuleName(request.getModuleName() != null ? request.getModuleName() : "默认模块");
        bug.setEnvironment(request.getEnvironment());
        bug.setStepsToReproduce(request.getStepsToReproduce() != null ? request.getStepsToReproduce() : new ArrayList<>());
        bug.setExpectedBehavior(request.getExpectedBehavior());
        bug.setActualBehavior(request.getActualBehavior());
        bug.setAttachments(request.getAttachments() != null ? request.getAttachments() : new ArrayList<>());
        
        BugCompat.UserInfo reporter = new BugCompat.UserInfo();
        reporter.setId(currentUserId);
        reporter.setName("当前用户");
        bug.setReporter(reporter);

        if (request.getAssignee() != null) {
            bug.setAssignee(request.getAssignee());
        } else {
            bug.setAssignee(reporter);
        }

        bug.setLinkedTestCases(request.getLinkedTestCases() != null ? request.getLinkedTestCases() : new ArrayList<>());
        bug.setTags(request.getTags() != null ? request.getTags() : new ArrayList<>());
        bug.setCreatedAt(LocalDateTime.now().toString());
        bug.setUpdatedAt(LocalDateTime.now().toString());

        List<BugCompat.StatusHistoryInfo> history = new ArrayList<>();
        BugCompat.StatusHistoryInfo hist = new BugCompat.StatusHistoryInfo();
        hist.setStatus("OPEN");
        hist.setChangedBy("当前用户");
        hist.setChangedAt(LocalDateTime.now().toString());
        hist.setComment("创建缺陷");
        history.add(hist);
        bug.setStatusHistory(history);

        BUGS.put(bug.getId(), bug);
        return Result.success(bug);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更新缺陷")
    public Result<BugCompat> updateBug(@PathVariable Long id, @RequestBody BugCompat request) {
        log.info("更新缺陷: id={}", id);
        BugCompat bug = BUGS.get(id);
        if (bug == null) {
            throw new BusinessException("缺陷不存在");
        }

        if (request.getTitle() != null) bug.setTitle(request.getTitle());
        if (request.getDescription() != null) bug.setDescription(request.getDescription());
        if (request.getSeverity() != null) bug.setSeverity(request.getSeverity());
        if (request.getPriority() != null) bug.setPriority(request.getPriority());
        if (request.getModuleId() != null) bug.setModuleId(request.getModuleId());
        if (request.getModuleName() != null) bug.setModuleName(request.getModuleName());
        if (request.getEnvironment() != null) bug.setEnvironment(request.getEnvironment());
        if (request.getStepsToReproduce() != null) bug.setStepsToReproduce(request.getStepsToReproduce());
        if (request.getExpectedBehavior() != null) bug.setExpectedBehavior(request.getExpectedBehavior());
        if (request.getActualBehavior() != null) bug.setActualBehavior(request.getActualBehavior());
        if (request.getAssignee() != null) bug.setAssignee(request.getAssignee());
        if (request.getLinkedTestCases() != null) bug.setLinkedTestCases(request.getLinkedTestCases());
        if (request.getTags() != null) bug.setTags(request.getTags());

        bug.setUpdatedAt(LocalDateTime.now().toString());
        BUGS.put(id, bug);
        return Result.success(bug);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更改缺陷状态")
    public Result<BugCompat> updateBugStatus(@PathVariable Long id, @RequestBody StatusUpdateRequest request) {
        log.info("更改缺陷状态: id={}, targetStatus={}", id, request.getStatus());
        BugCompat bug = BUGS.get(id);
        if (bug == null) {
            throw new BusinessException("缺陷不存在");
        }

        bug.setStatus(request.getStatus());
        bug.setUpdatedAt(LocalDateTime.now().toString());

        if ("RESOLVED".equalsIgnoreCase(request.getStatus())) {
            bug.setResolvedAt(LocalDateTime.now().toString());
        } else if ("CLOSED".equalsIgnoreCase(request.getStatus())) {
            bug.setClosedAt(LocalDateTime.now().toString());
        }

        // Add history
        List<BugCompat.StatusHistoryInfo> history = bug.getStatusHistory();
        if (history == null) {
            history = new ArrayList<>();
        }
        BugCompat.StatusHistoryInfo hist = new BugCompat.StatusHistoryInfo();
        hist.setStatus(request.getStatus());
        hist.setChangedBy("当前用户");
        hist.setChangedAt(LocalDateTime.now().toString());
        hist.setComment(request.getComment() != null ? request.getComment() : "修改状态");
        history.add(hist);
        bug.setStatusHistory(history);

        BUGS.put(id, bug);
        return Result.success(bug);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "删除缺陷")
    public Result<Void> deleteBug(@PathVariable Long id) {
        log.info("删除缺陷: id={}", id);
        BUGS.remove(id);
        COMMENTS.remove(id);
        return Result.success();
    }

    @PostMapping("/batch-delete")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "批量删除缺陷")
    public Result<Void> batchDeleteBugs(@RequestBody BatchDeleteRequest request) {
        log.info("批量删除缺陷");
        if (request.getIds() != null) {
            for (Long id : request.getIds()) {
                BUGS.remove(id);
                COMMENTS.remove(id);
            }
        }
        return Result.success();
    }

    // --- 评论子资源接口 ---

    @GetMapping("/{bugId}/comments")
    @PreAuthorize("hasAnyAuthority('testcase:list','test:view')")
    @Operation(summary = "获取缺陷的评论列表")
    public Result<List<BugCommentCompat>> getBugComments(@PathVariable Long bugId) {
        log.info("获取缺陷 {} 的评论列表", bugId);
        List<BugCommentCompat> list = COMMENTS.getOrDefault(bugId, new ArrayList<>());
        return Result.success(list);
    }

    @PostMapping("/{bugId}/comments")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "发表评论")
    public Result<BugCommentCompat> addBugComment(@PathVariable Long bugId, @RequestBody CommentCreateRequest request) {
        log.info("发表评论到缺陷 {}: {}", bugId, request.getContent());
        Long currentUserId = SecurityUtils.getCurrentUserId().orElse(1L);

        BugCommentCompat comment = new BugCommentCompat();
        comment.setId(COMMENT_ID_GEN.getAndIncrement());
        comment.setBugId(bugId);
        comment.setContent(request.getContent());
        
        BugCompat.UserInfo author = new BugCompat.UserInfo();
        author.setId(currentUserId);
        author.setName("当前用户");
        comment.setAuthor(author);
        comment.setAttachments(new ArrayList<>());
        comment.setCreatedAt(LocalDateTime.now().toString());
        comment.setUpdatedAt(LocalDateTime.now().toString());

        List<BugCommentCompat> list = COMMENTS.computeIfAbsent(bugId, k -> new ArrayList<>());
        list.add(comment);

        return Result.success(comment);
    }

    @DeleteMapping("/{bugId}/comments/{commentId}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "删除评论")
    public Result<Void> deleteBugComment(@PathVariable Long bugId, @PathVariable Long commentId) {
        log.info("删除缺陷 {} 的评论 {}", bugId, commentId);
        List<BugCommentCompat> list = COMMENTS.get(bugId);
        if (list != null) {
            list.removeIf(c -> c.getId().equals(commentId));
        }
        return Result.success();
    }
}
