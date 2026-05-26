package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Frontend integration compatibility endpoints used by local dev smoke tests.
 * These endpoints unblock frontend-backend联调 for routes that are already wired in frontend
 * but not yet fully implemented in backend modules.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "联调兼容接口", description = "本地联调阶段的临时兼容接口")
public class FrontendIntegrationCompatController {

    private static final Map<Long, Set<String>> ROLE_PERMISSION_SELECTION = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, Object>> NOTIFICATION_RULES = new ConcurrentHashMap<>();
    private static final AtomicLong NOTIFICATION_RULE_SEQ = new AtomicLong(1000);

    @GetMapping("/dashboard/dev/task-flow")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "开发工作台任务流（联调兼容）")
    public Result<Map<String, Object>> getDevTaskFlow() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("myTasks", defaultDevTasks());
        data.put("prQueue", defaultPrQueue());
        data.put("bugList", defaultBugList());
        data.put("buildPipeline", defaultBuildPipeline());
        data.put("agentConsole", Map.of(
                "activeAgents", 2,
                "suggestionsPending", 1
        ));
        return Result.success(data);
    }

    @GetMapping("/dashboard/pm/feedback-aggregate")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "产品反馈聚合（联调兼容）")
    public Result<Map<String, Object>> getPmFeedbackAggregate() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("urgentTopics", List.of(
                Map.of(
                        "topic", "登录流程稳定性",
                        "feedbackCount", 5,
                        "sentiment", "negative",
                        "suggestedAction", "investigate"
                )
        ));
        data.put("prdDrafts", List.of(
                Map.of(
                        "id", 1001,
                        "title", "统一权限契约治理方案",
                        "updatedAt", Instant.now().toString(),
                        "status", "DRAFT"
                )
        ));
        data.put("experimentDecisions", new ArrayList<>());
        data.put("competitorRadar", new ArrayList<>());
        return Result.success(data);
    }

    @GetMapping("/workspaces/personalized-cards")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "个性化卡片列表（联调兼容）")
    public Result<List<Map<String, Object>>> getPersonalizedCards(
            @RequestParam(required = false) String role) {
        String effectiveRole = role == null || role.isBlank() ? "ROLE_DEVELOPER" : role;
        return Result.success(defaultCardsByRole(effectiveRole));
    }

    @PostMapping("/workspaces/personalized-cards/order")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "个性化卡片排序保存（联调兼容）")
    public Result<Map<String, Object>> saveCardOrder(
            @RequestBody(required = false) Map<String, Object> payload,
            @RequestParam(required = false) String role) {
        log.info("保存个性化卡片顺序(联调兼容), role={}, payload={}", role, payload);
        return Result.success(Map.of("success", true));
    }

    @GetMapping("/dashboard/exec/portfolio")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "高层工作台组合数据（联调兼容）")
    public Result<Map<String, Object>> getExecPortfolio() {
        Map<String, Object> pulse = new LinkedHashMap<>();
        pulse.put("activeProjects", 12);
        pulse.put("quarterRevenue", 2800000);
        pulse.put("riskCount", Map.of("critical", 1, "high", 2, "med", 4, "low", 6));
        pulse.put("agentUptime", 99.2);
        pulse.put("deploymentVelocity", 14);

        List<Map<String, Object>> portfolios = List.of(
                Map.of("id", "core", "name", "核心交付线", "projectCount", 5, "healthScore", 82, "deltaWoW", 4),
                Map.of("id", "growth", "name", "增长创新线", "projectCount", 4, "healthScore", 75, "deltaWoW", 2),
                Map.of("id", "external", "name", "外部协同线", "projectCount", 3, "healthScore", 68, "deltaWoW", -1)
        );

        List<Map<String, Object>> riskQueue = List.of(
                Map.of(
                        "id", 81001,
                        "projectName", "权限治理一期",
                        "severity", "critical",
                        "submittedBy", "pm_user",
                        "submittedAt", Instant.now().toString(),
                        "summary", "需高层确认高风险权限回收窗口"
                )
        );

        return Result.success(Map.of(
                "pulse", pulse,
                "portfolios", portfolios,
                "riskApprovalQueue", riskQueue
        ));
    }

    @GetMapping("/dashboard/qa/lab")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "QA实验室数据（联调兼容）")
    public Result<Map<String, Object>> getQaLab() {
        return Result.success(Map.of(
                "testMatrix", List.of(
                        Map.of("suiteId", 1, "suiteName", "Auth Regression", "coverage", 86, "lastRun", Instant.now().toString(), "pass", 112, "fail", 3, "skip", 7),
                        Map.of("suiteId", 2, "suiteName", "Project Workflow", "coverage", 79, "lastRun", Instant.now().toString(), "pass", 74, "fail", 5, "skip", 4)
                ),
                "defectLifecycle", List.of(
                        Map.of("id", 701, "title", "审批页接口异常", "state", "in-progress", "severity", "HIGH", "age", 2),
                        Map.of("id", 702, "title", "通知设置接口缺失", "state", "new", "severity", "MEDIUM", "age", 1)
                ),
                "releaseGate", Map.of("sprintId", 42, "decision", "pending", "blockers", List.of("审批链路回归未完成")),
                "aiTestQueue", List.of(
                        Map.of("id", 9901, "suggestedCase", "跨角色收件箱审批回归", "confidence", 0.92, "awaitingHumanReview", true)
                )
        ));
    }

    @GetMapping("/dashboard/ext-vendor/scope")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "供应商协同数据（联调兼容）")
    public Result<Map<String, Object>> getVendorScope() {
        return Result.success(Map.of(
                "contracts", List.of(
                        Map.of("id", 1, "name", "交付合同A", "status", "active", "amount", 680000, "currency", "CNY"),
                        Map.of("id", 2, "name", "交付合同B", "status", "active", "amount", 320000, "currency", "CNY")
                ),
                "deliverables", List.of(
                        Map.of("id", 11, "contractId", 1, "title", "接口联调报告", "state", "submitted", "dueAt", Instant.now().plusSeconds(86400L * 7).toString())
                ),
                "paymentSchedule", List.of(
                        Map.of("milestone", "需求冻结", "amount", 200000, "expectedDate", "2026-06-10", "status", "paid"),
                        Map.of("milestone", "联调完成", "amount", 300000, "expectedDate", "2026-06-20", "status", "pending")
                ),
                "auditTrail", List.of()
        ));
    }

    @GetMapping("/dashboard/ext-auditor/timeline")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "外部审计时间线（联调兼容）")
    public Result<Map<String, Object>> getAuditorTimeline() {
        return Result.success(Map.of(
                "changes", List.of(
                        Map.of(
                                "id", 501, "projectId", 1, "actor", "admin", "action", "role.permission.update",
                                "before", Map.of("permissionCount", 32), "after", Map.of("permissionCount", 36),
                                "timestamp", Instant.now().toString(), "riskScore", 72
                        )
                ),
                "flaggedItems", List.of(
                        Map.of("id", 21, "reason", "高风险权限变更待复核", "flaggedAt", Instant.now().toString(), "followUpRequired", true)
                ),
                "policyMatrix", List.of(
                        Map.of("policy", "Least Privilege", "compliance", "warning"),
                        Map.of("policy", "Audit Retention", "compliance", "pass")
                )
        ));
    }

    @GetMapping("/dashboard/ext-customer/health")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "客户健康度数据（联调兼容）")
    public Result<Map<String, Object>> getCustomerHealth() {
        return Result.success(Map.of(
                "projects", List.of(
                        Map.of(
                                "id", 1,
                                "name", "ProManage 联调项目",
                                "healthScore", 76,
                                "milestones", List.of(
                                        Map.of("name", "开发联调", "dueAt", "2026-06-01", "status", "in-progress", "progress", 70),
                                        Map.of("name", "验收回归", "dueAt", "2026-06-08", "status", "pending", "progress", 20)
                                ),
                                "pendingAcceptance", List.of(
                                        Map.of("changeId", 9001, "summary", "权限策略切换方案", "submittedAt", Instant.now().toString(), "requiresDecision", true)
                                )
                        )
                ),
                "feedbackHistory", List.of(
                        Map.of("id", 301, "topic", "审批体验优化", "submittedAt", Instant.now().minusSeconds(86400L * 3).toString(), "resolvedAt", Instant.now().toString())
                )
        ));
    }

    @GetMapping("/workspaces")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "工作空间列表（联调兼容）")
    public Result<List<Map<String, Object>>> getWorkspaces() {
        return Result.success(List.of(
                workspace(1, "默认工作空间", "DEFAULT", "本地联调默认空间"),
                workspace(2, "外部协同空间", "EXTERNAL", "供应商与审计协同空间")
        ));
    }

    @GetMapping("/workspaces/{workspaceId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "工作空间详情（联调兼容）")
    public Result<Map<String, Object>> getWorkspace(@PathVariable Long workspaceId) {
        return Result.success(workspace(
                workspaceId.intValue(),
                "工作空间-" + workspaceId,
                "WS-" + workspaceId,
                "联调兼容工作空间详情"
        ));
    }

    @GetMapping("/feed")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "订阅动态列表（联调兼容）")
    public Result<Map<String, Object>> getFeed(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String type) {
        List<Map<String, Object>> all = new ArrayList<>();
        all.add(feedItem(1, "project", "创建了", "项目【权限治理一期】", "/projects/1"));
        all.add(feedItem(2, "document", "更新了", "文档【联调缺陷清单】", "/documents/1"));
        all.add(feedItem(3, "task", "完成了", "任务【补齐兼容接口】", "/tasks"));
        all.add(feedItem(4, "change", "提交了", "变更【认证链路重构】", "/changes"));

        List<Map<String, Object>> filtered = all.stream()
                .filter(item -> type == null || "all".equalsIgnoreCase(type) || type.equals(item.get("type")))
                .toList();

        return Result.success(toPageResult(filtered, page, pageSize));
    }

    @GetMapping("/admin/roles")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "角色列表（联调兼容）")
    public Result<List<Map<String, Object>>> getRoleList() {
        return Result.success(List.of(
                Map.of("id", 1, "roleCode", "ADMIN", "roleName", "系统管理员", "description", "系统管理"),
                Map.of("id", 2, "roleCode", "SUPER_ADMIN", "roleName", "超级管理员", "description", "全局管理"),
                Map.of("id", 3, "roleCode", "DEVELOPER", "roleName", "开发", "description", "开发协作")
        ));
    }

    @GetMapping("/admin/roles/{roleId}/permissions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "角色权限树（联调兼容）")
    public Result<List<Map<String, Object>>> getRolePermissions(@PathVariable Long roleId) {
        Set<String> selected = ROLE_PERMISSION_SELECTION.computeIfAbsent(roleId, key -> new HashSet<>(List.of(
                "project:view", "document:view", "task:view", "change:view", "audit:view"
        )));
        return Result.success(permissionTree(selected));
    }

    @PutMapping("/admin/roles/{roleId}/permissions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "更新角色权限（联调兼容）")
    public Result<Map<String, Object>> updateRolePermissions(
            @PathVariable Long roleId,
            @RequestBody(required = false) Map<String, Object> payload) {
        List<String> permissionCodes = new ArrayList<>();
        if (payload != null && payload.get("permissionCodes") instanceof List<?> list) {
            for (Object value : list) {
                if (value != null) {
                    permissionCodes.add(String.valueOf(value));
                }
            }
        }
        ROLE_PERMISSION_SELECTION.put(roleId, new HashSet<>(permissionCodes));
        return Result.success(Map.of("success", true));
    }

    @GetMapping("/admin/policies")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "策略列表（联调兼容）")
    public Result<List<Map<String, Object>>> getPolicyList() {
        return Result.success(List.of(
                Map.of("id", 101, "name", "高风险审批二次确认", "scope", "GLOBAL", "riskLevel", "HIGH", "enabled", true, "updatedAt", Instant.now().toString()),
                Map.of("id", 102, "name", "外部角色只读隔离", "scope", "EXTERNAL", "riskLevel", "MEDIUM", "enabled", true, "updatedAt", Instant.now().toString())
        ));
    }

    @GetMapping("/admin/audit-logs")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审计日志分页（联调兼容）")
    public Result<Map<String, Object>> getAuditLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        List<Map<String, Object>> list = List.of(
                Map.of("id", 5001, "actorName", "admin", "action", "role.permission.update", "resourceType", "ROLE", "resourceId", "1", "result", "SUCCESS", "traceId", "TRACE-5001", "createdAt", Instant.now().toString()),
                Map.of("id", 5002, "actorName", "pm_user", "action", "change.submit", "resourceType", "CHANGE", "resourceId", "9001", "result", "SUCCESS", "traceId", "TRACE-5002", "createdAt", Instant.now().minusSeconds(600).toString())
        );
        return Result.success(toPageResult(list, page, pageSize));
    }

    @GetMapping("/admin/audit-logs/{logId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审计日志详情（联调兼容）")
    public Result<Map<String, Object>> getAuditLogDetail(@PathVariable Long logId) {
        return Result.success(Map.of(
                "id", logId,
                "actorName", "admin",
                "action", "role.permission.update",
                "resourceType", "ROLE",
                "resourceId", "1",
                "result", "SUCCESS",
                "traceId", "TRACE-" + logId,
                "createdAt", Instant.now().toString(),
                "beforeJson", Map.of("permissionCount", 32),
                "afterJson", Map.of("permissionCount", 36)
        ));
    }

    @GetMapping("/inbox/items")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "收件箱列表（联调兼容）")
    public Result<Map<String, Object>> getInboxItems(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        List<Map<String, Object>> list = List.of(
                inboxItem(9101, "TASK", "修复审批链路", "PENDING", "HIGH", "TASK", "3001", "/tasks"),
                inboxItem(9102, "APPROVAL", "审批权限策略更新", "PROCESSING", "CRITICAL", "CHANGE", "9001", "/inbox/approvals")
        );
        return Result.success(toPageResult(list, page, pageSize));
    }

    @GetMapping("/inbox/items/{itemId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "收件箱详情（联调兼容）")
    public Result<Map<String, Object>> getInboxItemDetail(@PathVariable Long itemId) {
        return Result.success(inboxItem(itemId.intValue(), "APPROVAL", "审批权限策略更新", "PENDING", "HIGH", "CHANGE", "9001", "/inbox/approvals"));
    }

    @PostMapping("/inbox/items/read")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量标记完成（联调兼容）")
    public Result<Map<String, Object>> markInboxItemsRead(@RequestBody(required = false) Map<String, Object> payload) {
        int count = extractArraySize(payload, "itemIds");
        return Result.success(Map.of("success", true, "affectedCount", count));
    }

    @PostMapping("/inbox/items/claim")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量认领（联调兼容）")
    public Result<Map<String, Object>> claimInboxItems(@RequestBody(required = false) Map<String, Object> payload) {
        int count = extractArraySize(payload, "itemIds");
        return Result.success(Map.of("success", true, "affectedCount", count));
    }

    @PostMapping("/inbox/items/archive")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量归档（联调兼容）")
    public Result<Map<String, Object>> archiveInboxItems(@RequestBody(required = false) Map<String, Object> payload) {
        int count = extractArraySize(payload, "itemIds");
        return Result.success(Map.of("success", true, "affectedCount", count));
    }

    @GetMapping("/inbox/approvals")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批队列（联调兼容）")
    public Result<Map<String, Object>> getInboxApprovals(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String riskLevel) {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(approvalItem(9301, "权限策略变更审批", "CRITICAL", "POLICY", "101", "admin"));
        list.add(approvalItem(9302, "供应商交付验收", "HIGH", "DELIVERABLE", "5001", "pm_user"));
        if (riskLevel != null && !riskLevel.isBlank()) {
            list = list.stream().filter(item -> riskLevel.equals(item.get("riskLevel"))).toList();
        }
        return Result.success(toPageResult(list, page, pageSize));
    }

    @PostMapping("/inbox/approvals/{approvalId}/approve")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批通过（联调兼容）")
    public Result<Map<String, Object>> approveInboxItem(@PathVariable Long approvalId, @RequestBody(required = false) Map<String, Object> payload) {
        log.info("审批通过(联调兼容), approvalId={}, payload={}", approvalId, payload);
        return Result.success(Map.of("success", true));
    }

    @PostMapping("/inbox/approvals/{approvalId}/reject")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批拒绝（联调兼容）")
    public Result<Map<String, Object>> rejectInboxItem(@PathVariable Long approvalId, @RequestBody(required = false) Map<String, Object> payload) {
        log.info("审批拒绝(联调兼容), approvalId={}, payload={}", approvalId, payload);
        return Result.success(Map.of("success", true));
    }

    @PostMapping("/inbox/approvals/{approvalId}/reassign")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批转交（联调兼容）")
    public Result<Map<String, Object>> reassignInboxItem(@PathVariable Long approvalId, @RequestBody(required = false) Map<String, Object> payload) {
        log.info("审批转交(联调兼容), approvalId={}, payload={}", approvalId, payload);
        return Result.success(Map.of("success", true));
    }

    @GetMapping("/notifications/settings")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "通知偏好设置（联调兼容）")
    public Result<Map<String, Object>> getNotificationSettings() {
        return Result.success(Map.of(
                "emailEnabled", true,
                "pushEnabled", true,
                "types", Map.of(
                        "SYSTEM", true, "TASK", true, "DOCUMENT", true, "CHANGE", true,
                        "TEST", true, "COMMENT", true, "MENTION", true, "APPROVAL", true
                )
        ));
    }

    @PutMapping("/notifications/settings")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "更新通知偏好设置（联调兼容）")
    public Result<Map<String, Object>> updateNotificationSettings(@RequestBody(required = false) Map<String, Object> payload) {
        return Result.success(payload == null ? getNotificationSettings().getData() : payload);
    }

    @GetMapping("/notifications/rules")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "通知规则列表（联调兼容）")
    public Result<List<Map<String, Object>>> getNotificationRules() {
        ensureDefaultRule();
        return Result.success(NOTIFICATION_RULES.values().stream()
                .sorted(Comparator.comparing(rule -> String.valueOf(rule.get("id"))))
                .toList());
    }

    @PostMapping("/notifications/rules")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "创建通知规则（联调兼容）")
    public Result<Map<String, Object>> createNotificationRule(@RequestBody(required = false) Map<String, Object> payload) {
        long id = NOTIFICATION_RULE_SEQ.incrementAndGet();
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("id", String.valueOf(id));
        rule.put("name", payload == null ? "新规则" : payload.getOrDefault("name", "新规则"));
        rule.put("trigger", payload == null ? Map.of("field", "priority", "operator", "EQUALS", "value", "HIGH") : payload.getOrDefault("trigger", Map.of()));
        rule.put("channels", payload == null ? List.of("push") : payload.getOrDefault("channels", List.of("push")));
        rule.put("enabled", payload == null || !payload.containsKey("enabled") || Boolean.TRUE.equals(payload.get("enabled")));
        NOTIFICATION_RULES.put(String.valueOf(id), rule);
        return Result.success(rule);
    }

    @PutMapping("/notifications/rules/{ruleId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "更新通知规则（联调兼容）")
    public Result<Map<String, Object>> updateNotificationRule(@PathVariable String ruleId, @RequestBody(required = false) Map<String, Object> payload) {
        ensureDefaultRule();
        Map<String, Object> existing = NOTIFICATION_RULES.getOrDefault(ruleId, new LinkedHashMap<>());
        Map<String, Object> merged = new LinkedHashMap<>(existing);
        if (payload != null) {
            merged.putAll(payload);
        }
        merged.put("id", ruleId);
        NOTIFICATION_RULES.put(ruleId, merged);
        return Result.success(merged);
    }

    @DeleteMapping("/notifications/rules/{ruleId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "删除通知规则（联调兼容）")
    public Result<Map<String, Object>> deleteNotificationRule(@PathVariable String ruleId) {
        NOTIFICATION_RULES.remove(ruleId);
        return Result.success(Map.of("success", true));
    }

    @PutMapping("/notifications/{id}/read")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "标记通知已读（联调兼容别名）")
    public Result<Map<String, Object>> markNotificationReadAlias(@PathVariable Long id) {
        return Result.success(Map.of("success", true, "id", id));
    }

    @PutMapping("/notifications/read-all")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "全部标记已读（联调兼容别名）")
    public Result<Map<String, Object>> markAllReadAlias() {
        return Result.success(Map.of("success", true));
    }

    @PostMapping("/notifications/batch-delete")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量删除通知（联调兼容别名）")
    public Result<Map<String, Object>> batchDeleteNotificationAlias(@RequestBody(required = false) Map<String, Object> payload) {
        int count = extractArraySize(payload, "ids");
        return Result.success(Map.of("success", true, "affectedCount", count));
    }

    @DeleteMapping("/notifications/clear-read")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "清空已读通知（联调兼容别名）")
    public Result<Map<String, Object>> clearReadNotificationAlias() {
        return Result.success(Map.of("success", true));
    }

    @GetMapping("/projects/{projectId}/statistics")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "项目统计别名（联调兼容）")
    public Result<Map<String, Object>> getProjectStatisticsAlias(@PathVariable Long projectId) {
        return Result.success(Map.of(
                "projectId", projectId,
                "taskTotal", 42,
                "taskDone", 29,
                "documentTotal", 18,
                "memberTotal", 7
        ));
    }

    @GetMapping("/tasks")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "全局任务列表（联调兼容）")
    public Result<Map<String, Object>> getTasks(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        List<Map<String, Object>> tasks = List.of(
                Map.of("id", 3001, "projectId", 1, "title", "补齐兼容接口", "status", 1, "priority", 2, "assigneeId", 1, "reporterId", 1),
                Map.of("id", 3002, "projectId", 1, "title", "修复权限回落", "status", 0, "priority", 3, "assigneeId", 1, "reporterId", 1)
        );
        return Result.success(toPageResult(tasks, page, pageSize));
    }

    @GetMapping("/sprints")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "迭代列表（联调兼容）")
    public Result<List<Map<String, Object>>> getSprints() {
        Map<String, Object> sprint = new LinkedHashMap<>();
        sprint.put("id", 4201);
        sprint.put("name", "Sprint 42");
        sprint.put("description", "联调稳定性修复");
        sprint.put("projectId", 1);
        sprint.put("status", "active");
        sprint.put("startDate", "2026-05-20");
        sprint.put("endDate", "2026-05-31");
        sprint.put("taskCount", 12);
        sprint.put("completedTaskCount", 7);
        sprint.put("progress", 58);
        sprint.put("createdAt", Instant.now().minusSeconds(86400L * 7).toString());
        sprint.put("updatedAt", Instant.now().toString());
        return Result.success(List.of(sprint));
    }

    @GetMapping("/tasks/stats")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "任务统计（联调兼容）")
    public Result<Map<String, Object>> getTaskStats() {
        return Result.success(Map.of(
                "total", 28,
                "completed", 16,
                "inProgress", 7,
                "testing", 2,
                "todo", 3,
                "completionRate", 57,
                "overdue", 1,
                "todayDue", 2
        ));
    }

    @GetMapping("/tasks/tags")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "任务标签列表（联调兼容）")
    public Result<List<String>> getTaskTags() {
        return Result.success(List.of("联调", "权限", "回归", "P0"));
    }

    @GetMapping("/test/cases")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "测试用例列表（联调兼容）")
    public Result<Map<String, Object>> getTestCases(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        Map<String, Object> testCase = new LinkedHashMap<>();
        testCase.put("id", 6101);
        testCase.put("title", "登录成功链路");
        testCase.put("description", "验证登录后 me/permissions 正常返回");
        testCase.put("priority", "HIGH");
        testCase.put("status", "READY");
        testCase.put("type", "FUNCTIONAL");
        testCase.put("projectId", 1);
        testCase.put("moduleId", 101);
        testCase.put("moduleName", "认证中心");
        testCase.put("steps", List.of(
                Map.of("id", 1, "stepNumber", 1, "description", "输入账号密码", "expectedResult", "登录成功")
        ));
        testCase.put("author", Map.of("id", 1, "name", "admin"));
        testCase.put("tags", List.of("auth", "smoke"));
        testCase.put("executionCount", 8);
        testCase.put("passedCount", 7);
        testCase.put("failedCount", 1);
        testCase.put("createdAt", Instant.now().minusSeconds(86400L * 3).toString());
        testCase.put("updatedAt", Instant.now().toString());
        List<Map<String, Object>> cases = List.of(testCase);
        return Result.success(toPageResult(cases, page, pageSize));
    }

    @GetMapping("/test/statistics")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "测试统计（联调兼容）")
    public Result<Map<String, Object>> getTestStatistics() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("testCaseStats", Map.of(
                "total", 24,
                "draft", 2,
                "ready", 13,
                "passed", 7,
                "failed", 1,
                "blocked", 1,
                "skipped", 0,
                "passRate", 87
        ));
        payload.put("bugStats", Map.of(
                "total", 11,
                "open", 3,
                "inProgress", 2,
                "resolved", 4,
                "closed", 2,
                "reopened", 0,
                "byPriority", Map.of("critical", 1, "high", 2, "medium", 5, "low", 3),
                "bySeverity", Map.of("blocker", 0, "critical", 1, "major", 4, "minor", 5, "trivial", 1)
        ));
        payload.put("executionStats", Map.of(
                "totalExecutions", 56,
                "recentExecutions", List.of(),
                "passRate", 89,
                "avgDuration", 134
        ));
        payload.put("testPlanStats", Map.of(
                "total", 4,
                "planning", 1,
                "inProgress", 2,
                "completed", 1,
                "cancelled", 0
        ));
        return Result.success(payload);
    }

    @GetMapping("/change-requests")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "全局变更列表（联调兼容）")
    public Result<Map<String, Object>> getChangeRequests(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        List<Map<String, Object>> changes = List.of(
                Map.of("id", 9001, "projectId", 1, "title", "权限契约重构", "status", "UNDER_REVIEW", "priority", 2, "impactLevel", "HIGH"),
                Map.of("id", 9002, "projectId", 1, "title", "收件箱审批回归", "status", "DRAFT", "priority", 1, "impactLevel", "MEDIUM")
        );
        return Result.success(toPageResult(changes, page, pageSize));
    }

    @GetMapping("/change-requests/statistics")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "变更统计（联调兼容）")
    public Result<Map<String, Object>> getChangeStatistics() {
        return Result.success(Map.of(
                "total", 12,
                "draft", 3,
                "underReview", 4,
                "approved", 3,
                "rejected", 2
        ));
    }

    @PostMapping("/change-requests/{changeRequestId}/implement")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "变更实施（联调兼容）")
    public Result<Map<String, Object>> implementChange(@PathVariable Long changeRequestId) {
        return Result.success(Map.of("id", changeRequestId, "status", "IMPLEMENTING"));
    }

    @PostMapping("/change-requests/{changeRequestId}/complete")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "变更完成（联调兼容）")
    public Result<Map<String, Object>> completeChange(@PathVariable Long changeRequestId) {
        return Result.success(Map.of("id", changeRequestId, "status", "DONE"));
    }

    @GetMapping("/search/changes")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "变更搜索（联调兼容）")
    public Result<Map<String, Object>> searchChanges(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        String q = keyword == null ? "" : keyword;
        List<Map<String, Object>> list = List.of(
                searchItem(9001, "change", "权限契约重构", "变更请求", "/changes", q),
                searchItem(9002, "change", "审批流兼容修复", "变更请求", "/changes", q)
        );
        return Result.success(toPageResult(list, page, pageSize));
    }

    private List<Map<String, Object>> defaultCardsByRole(String role) {
        if ("ROLE_DEVELOPER".equals(role)) {
            return List.of(
                    card("dev-tasks", "待办任务", "METRIC", "DevTaskMetricCard", role, "small"),
                    card("dev-bugs", "活跃缺陷", "METRIC", "DevBugMetricCard", role, "small"),
                    card("dev-prs", "PR评审", "METRIC", "DevPrMetricCard", role, "small"),
                    card("dev-defects", "缺陷与流水线", "LIST", "DevDefectPipelineCard", role, "large")
            );
        }
        if ("ROLE_QA".equals(role)) {
            return List.of(
                    card("qa-matrix", "测试矩阵", "CHART", "QaMatrixCard", role, "large"),
                    card("qa-defects", "缺陷生命周期", "LIST", "QaDefectLifecycleCard", role, "medium")
            );
        }
        return List.of(
                card("pm-topics", "反馈聚合", "LIST", "PmFeedbackTopicsCard", "ROLE_PROJECT_MANAGER", "large"),
                card("pm-prd", "PRD草稿", "LIST", "PmPrdDraftCard", "ROLE_PROJECT_MANAGER", "medium")
        );
    }

    private Map<String, Object> card(
            String id,
            String title,
            String type,
            String componentName,
            String role,
            String size) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("title", title);
        m.put("type", type);
        m.put("componentName", componentName);
        m.put("role", role);
        m.put("size", size);
        return m;
    }

    private List<Map<String, Object>> defaultDevTasks() {
        return List.of(
                Map.of("id", 2001, "title", "修复权限契约不一致", "status", "IN_PROGRESS", "priority", "HIGH", "sprintId", 42),
                Map.of("id", 2002, "title", "补齐联调兼容接口", "status", "TODO", "priority", "MEDIUM", "sprintId", 42)
        );
    }

    private List<Map<String, Object>> defaultPrQueue() {
        return List.of(
                Map.of(
                        "id", 3001,
                        "title", "fix: dashboard integration compatibility",
                        "repo", "promanage",
                        "author", "admin",
                        "reviewersRequested", List.of("qa_user"),
                        "state", "open"
                )
        );
    }

    private List<Map<String, Object>> defaultBugList() {
        return List.of(
                Map.of(
                        "id", 4001,
                        "title", "Dashboard route missing compatibility endpoints",
                        "severity", "HIGH",
                        "reportedAt", Instant.now().toString()
                )
        );
    }

    private List<Map<String, Object>> defaultBuildPipeline() {
        return List.of(
                Map.of("stage", "compile", "status", "success", "durationMs", 1300),
                Map.of("stage", "unit-test", "status", "success", "durationMs", 2400),
                Map.of("stage", "integration", "status", "running")
        );
    }

    private Map<String, Object> workspace(int id, String name, String code, String description) {
        return Map.of(
                "id", id,
                "name", name,
                "code", code,
                "description", description,
                "status", "ACTIVE",
                "createdAt", Instant.now().toString(),
                "updatedAt", Instant.now().toString()
        );
    }

    private Map<String, Object> feedItem(int id, String type, String action, String title, String entityUrl) {
        return Map.of(
                "id", id,
                "type", type,
                "title", title,
                "action", action,
                "content", "联调兼容数据流事件",
                "createdAt", Instant.now().toString(),
                "creator", Map.of("id", 1, "name", "admin"),
                "entityId", id,
                "entityUrl", entityUrl
        );
    }

    private Map<String, Object> inboxItem(int id, String type, String title, String status, String priority, String entityType, String entityId, String entityUrl) {
        return Map.of(
                "id", id,
                "type", type,
                "title", title,
                "status", status,
                "priority", priority,
                "entityType", entityType,
                "entityId", entityId,
                "entityUrl", entityUrl,
                "traceId", "TRACE-" + id,
                "createdAt", Instant.now().toString()
        );
    }

    private Map<String, Object> approvalItem(int id, String title, String riskLevel, String sourceType, String sourceId, String assigneeName) {
        return Map.of(
                "id", id,
                "title", title,
                "riskLevel", riskLevel,
                "sourceType", sourceType,
                "sourceId", sourceId,
                "assigneeName", assigneeName,
                "createdAt", Instant.now().toString()
        );
    }

    private List<Map<String, Object>> permissionTree(Set<String> selected) {
        return List.of(
                permissionNode("project", "项目管理", selected, List.of(
                        permissionNode("project:view", "查看项目", selected, List.of()),
                        permissionNode("project:update", "编辑项目", selected, List.of())
                )),
                permissionNode("document", "文档管理", selected, List.of(
                        permissionNode("document:view", "查看文档", selected, List.of()),
                        permissionNode("document:edit", "编辑文档", selected, List.of())
                )),
                permissionNode("audit", "审计中心", selected, List.of(
                        permissionNode("audit:view", "查看审计", selected, List.of())
                ))
        );
    }

    private Map<String, Object> permissionNode(String code, String name, Set<String> selected, List<Map<String, Object>> children) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("code", code);
        node.put("name", name);
        node.put("checked", selected.contains(code));
        if (!children.isEmpty()) {
            node.put("children", children);
        }
        return node;
    }

    private Map<String, Object> toPageResult(List<Map<String, Object>> fullList, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safePageSize = Math.max(1, pageSize);
        int total = fullList.size();
        int fromIndex = Math.min((safePage - 1) * safePageSize, total);
        int toIndex = Math.min(fromIndex + safePageSize, total);
        List<Map<String, Object>> list = fullList.subList(fromIndex, toIndex);
        int totalPages = (int) Math.ceil((double) total / safePageSize);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", list);
        data.put("total", total);
        data.put("page", safePage);
        data.put("pageSize", safePageSize);
        data.put("totalPages", totalPages);
        return data;
    }

    private int extractArraySize(Map<String, Object> payload, String key) {
        if (payload == null) {
            return 0;
        }
        Object value = payload.get(key);
        if (value instanceof List<?> list) {
            return list.size();
        }
        return 0;
    }

    private void ensureDefaultRule() {
        if (!NOTIFICATION_RULES.isEmpty()) {
            return;
        }
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("id", "1001");
        rule.put("name", "高优先级邮件转发");
        rule.put("trigger", Map.of("field", "priority", "operator", "EQUALS", "value", "HIGH"));
        rule.put("channels", List.of("email", "push"));
        rule.put("enabled", true);
        NOTIFICATION_RULES.put("1001", rule);
    }

    private Map<String, Object> searchItem(long id, String type, String title, String description, String url, String keyword) {
        String highlighted = keyword == null || keyword.isBlank() ? title : title.replace(keyword, "<mark>" + keyword + "</mark>");
        return Map.of(
                "id", id,
                "type", type,
                "title", title,
                "description", description,
                "url", url,
                "createdAt", Instant.now().toString(),
                "creator", Map.of("id", 1, "name", "admin"),
                "highlight", Map.of("title", highlighted)
        );
    }
}
