package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.entity.User;
import com.promanage.service.entity.AuditLog;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TestCase;
import com.promanage.service.entity.UserEvent;
import com.promanage.service.mapper.AuditLogMapper;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.ProjectMemberMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.TestCaseMapper;
import com.promanage.service.mapper.UserEventMapper;
import com.promanage.service.IDashboardService;
import com.promanage.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements IDashboardService {

    private static final int MAX_ROWS = 200;

    private final TaskMapper taskMapper;
    private final ChangeRequestMapper changeRequestMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final TestCaseMapper testCaseMapper;
    private final AuditLogMapper auditLogMapper;
    private final UserEventMapper userEventMapper;
    private final IUserService userService;

    @Override
    public Map<String, Object> getDevTaskFlow(Long userId) {
        List<Task> myTasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .eq(Task::getDeleted, false)
                .orderByDesc(Task::getUpdateTime)
                .last("LIMIT " + MAX_ROWS));
        List<ChangeRequest> changes = changeRequestMapper.selectList(new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getDeleted, false)
                .and(w -> w.eq(ChangeRequest::getAssigneeId, userId).or().eq(ChangeRequest::getReviewerId, userId))
                .orderByDesc(ChangeRequest::getUpdateTime)
                .last("LIMIT " + MAX_ROWS));

        List<Map<String, Object>> taskItems = myTasks.stream().limit(20).map(task -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", task.getId());
            item.put("title", safeText(task.getTitle(), "未命名任务"));
            item.put("status", taskStatus(task.getStatus()));
            item.put("priority", priorityLabel(task.getPriority()));
            item.put("sprintId", task.getProjectId() == null ? 0L : task.getProjectId());
            return item;
        }).collect(Collectors.toList());

        List<Map<String, Object>> prQueue = changes.stream().limit(20).map(change -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", change.getId());
            item.put("title", safeText(change.getTitle(), "未命名变更"));
            item.put("repo", "project-" + safeLong(change.getProjectId(), 0L));
            item.put("author", resolveUserName(change.getRequesterId()));
            item.put("reviewersRequested", resolveReviewerList(change.getReviewerId()));
            item.put("state", changeState(change.getStatus()));
            return item;
        }).collect(Collectors.toList());

        List<Map<String, Object>> bugList = myTasks.stream()
                .filter(task -> task.getPriority() != null && task.getPriority() >= 3)
                .filter(task -> task.getStatus() == null || task.getStatus() != 3)
                .sorted(Comparator.comparing(Task::getUpdateTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(20)
                .map(task -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", task.getId());
                    item.put("title", safeText(task.getTitle(), "未命名缺陷"));
                    item.put("severity", priorityLabel(task.getPriority()));
                    item.put("reportedAt", toIso(task.getCreateTime()));
                    return item;
                })
                .collect(Collectors.toList());

        long totalCr = changes.size();
        long mergedCr = changes.stream().filter(change -> "merged".equals(changeState(change.getStatus()))).count();
        List<Map<String, Object>> buildPipeline = List.of();

        Map<String, Object> agentConsole = new LinkedHashMap<>();
        agentConsole.put("activeAgents", 0);
        agentConsole.put("suggestionsPending", 0);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("myTasks", taskItems);
        result.put("prQueue", prQueue);
        result.put("bugList", bugList);
        result.put("buildPipeline", buildPipeline);
        result.put("agentConsole", agentConsole);
        result.put("meta", Map.of("partial", true, "partialFields", List.of("buildPipeline", "agentConsole")));
        return result;
    }

    @Override
    public Map<String, Object> getPmFeedbackAggregate(Long userId) {
        Long orgId = resolveOrgId(userId);
        List<UserEvent> events = userEventMapper.selectList(new LambdaQueryWrapper<UserEvent>()
                .eq(UserEvent::getOrganizationId, orgId)
                .orderByDesc(UserEvent::getOccurredAt)
                .last("LIMIT " + MAX_ROWS));
        List<ChangeRequest> drafts = changeRequestMapper.selectList(new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getDeleted, false)
                .eq(ChangeRequest::getRequesterId, userId)
                .eq(ChangeRequest::getStatus, "DRAFT")
                .orderByDesc(ChangeRequest::getUpdateTime)
                .last("LIMIT 20"));

        Map<String, Long> topicCount = new LinkedHashMap<>();
        for (UserEvent event : events) {
            String topic = deriveTopic(event);
            if (topic == null) {
                continue;
            }
            topicCount.put(topic, topicCount.getOrDefault(topic, 0L) + 1);
        }
        List<Map<String, Object>> urgentTopics = topicCount.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(entry -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("topic", entry.getKey());
                    item.put("feedbackCount", entry.getValue());
                    item.put("sentiment", "negative");
                    item.put("suggestedAction", "investigate");
                    return item;
                })
                .collect(Collectors.toList());

        List<Map<String, Object>> prdDrafts = drafts.stream().map(change -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", change.getId());
            item.put("title", safeText(change.getTitle(), "未命名草稿"));
            item.put("updatedAt", toIso(change.getUpdateTime()));
            item.put("status", safeText(change.getStatus(), "DRAFT"));
            return item;
        }).collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("urgentTopics", urgentTopics);
        result.put("prdDrafts", prdDrafts);
        result.put("experimentDecisions", List.of());
        result.put("competitorRadar", List.of());
        return result;
    }

    @Override
    public Map<String, Object> getExecPortfolio(Long userId) {
        List<Project> projects = visibleProjects(userId);
        List<Long> projectIds = projects.stream().map(Project::getId).filter(Objects::nonNull).collect(Collectors.toList());
        List<ChangeRequest> changes;
        if (projectIds.isEmpty()) {
            // 用户无可见项目，返回空变更列表以避免泄露其他组织数据
            changes = List.of();
        } else {
            changes = changeRequestMapper.selectList(new LambdaQueryWrapper<ChangeRequest>()
                    .eq(ChangeRequest::getDeleted, false)
                    .in(ChangeRequest::getProjectId, projectIds)
                    .orderByDesc(ChangeRequest::getUpdateTime)
                    .last("LIMIT " + MAX_ROWS));
        }

        long critical = changes.stream().filter(change -> Objects.equals(change.getPriority(), 4)).count();
        long high = changes.stream().filter(change -> Objects.equals(change.getPriority(), 3)).count();
        long med = changes.stream().filter(change -> Objects.equals(change.getPriority(), 2)).count();
        long low = changes.stream().filter(change -> change.getPriority() == null || change.getPriority() <= 1).count();
        long deploymentVelocity = changes.stream()
                .filter(change -> "APPROVED".equalsIgnoreCase(change.getStatus()) || "IMPLEMENTED".equalsIgnoreCase(change.getStatus()))
                .filter(change -> change.getUpdateTime() != null && change.getUpdateTime().isAfter(LocalDateTime.now().minusDays(14)))
                .count();

        Map<String, Object> pulse = new LinkedHashMap<>();
        pulse.put("activeProjects", projects.stream().filter(project -> Objects.equals(project.getStatus(), 1)).count());
        pulse.put("quarterRevenue", 0);
        pulse.put("riskCount", Map.of("critical", critical, "high", high, "med", med, "low", low));
        pulse.put("agentUptime", calculateAgentUptime(resolveOrgId(userId)));
        pulse.put("deploymentVelocity", deploymentVelocity);

        Map<String, List<Project>> groupedByType = projects.stream()
                .collect(Collectors.groupingBy(project -> safeText(project.getType(), "DEFAULT"), LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> portfolios = groupedByType.entrySet().stream().limit(10).map(entry -> {
            List<Project> group = entry.getValue();
            int avgProgress = (int) Math.round(group.stream()
                    .map(project -> project.getProgress() == null ? 0 : project.getProgress())
                    .mapToInt(Integer::intValue)
                    .average()
                    .orElse(0));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", entry.getKey().toLowerCase(Locale.ROOT));
            item.put("name", entry.getKey());
            item.put("projectCount", group.size());
            item.put("healthScore", Math.max(0, Math.min(100, avgProgress)));
            item.put("deltaWoW", 0);
            return item;
        }).collect(Collectors.toList());

        Map<Long, String> projectNameMap = projects.stream().collect(Collectors.toMap(Project::getId, Project::getName, (a, b) -> a));
        List<Map<String, Object>> riskApprovalQueue = changes.stream()
                .filter(change -> "SUBMITTED".equalsIgnoreCase(change.getStatus()) || "UNDER_REVIEW".equalsIgnoreCase(change.getStatus()))
                .filter(change -> change.getPriority() != null && change.getPriority() >= 3)
                .sorted(Comparator.comparing(ChangeRequest::getUpdateTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(20)
                .map(change -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", change.getId());
                    item.put("projectName", safeText(projectNameMap.get(change.getProjectId()), "未知项目"));
                    item.put("severity", severity(change.getPriority()));
                    item.put("submittedBy", resolveUserName(change.getRequesterId()));
                    item.put("submittedAt", toIso(change.getSubmittedAt() == null ? change.getCreateTime() : change.getSubmittedAt()));
                    item.put("summary", safeText(change.getTitle(), "高风险审批"));
                    return item;
                }).collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pulse", pulse);
        result.put("portfolios", portfolios);
        result.put("riskApprovalQueue", riskApprovalQueue);
        return result;
    }

    @Override
    public Map<String, Object> getQaLab(Long userId) {
        Long orgId = resolveOrgId(userId);
        // 先按组织获取可见项目，再用项目范围过滤测试用例，避免跨组织数据泄露
        List<Project> orgProjects = projectMapper.selectList(new LambdaQueryWrapper<Project>()
                .eq(Project::getOrganizationId, orgId)
                .eq(Project::getDeleted, false)
                .last("LIMIT " + MAX_ROWS));
        Map<Long, String> projectNames = orgProjects.stream()
                .collect(Collectors.toMap(Project::getId, Project::getName, (a, b) -> a));
        List<Long> projectIds = new ArrayList<>(projectNames.keySet());

        List<TestCase> cases;
        if (projectIds.isEmpty()) {
            cases = List.of();
        } else {
            cases = testCaseMapper.selectList(new LambdaQueryWrapper<TestCase>()
                    .eq(TestCase::getDeleted, false)
                    .in(TestCase::getProjectId, projectIds)
                    .orderByDesc(TestCase::getUpdateTime)
                    .last("LIMIT " + MAX_ROWS));
        }

        Map<Long, List<TestCase>> byProject = cases.stream()
                .filter(item -> item.getProjectId() != null)
                .collect(Collectors.groupingBy(TestCase::getProjectId, LinkedHashMap::new, Collectors.toList()));

        List<Map<String, Object>> testMatrix = byProject.entrySet().stream().limit(20).map(entry -> {
            List<TestCase> group = entry.getValue();
            int pass = (int) group.stream().filter(item -> Objects.equals(item.getStatus(), 3)).count();
            int fail = (int) group.stream().filter(item -> Objects.equals(item.getStatus(), 4)).count();
            int skip = (int) group.stream().filter(item -> Objects.equals(item.getStatus(), 6)).count();
            int total = group.size();
            int coverage = total == 0 ? 0 : (int) Math.round((pass * 100.0) / total);

            LocalDateTime latest = group.stream()
                    .map(item -> item.getLastExecutedAt() == null ? item.getUpdateTime() : item.getLastExecutedAt())
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(null);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("suiteId", entry.getKey());
            row.put("suiteName", safeText(projectNames.get(entry.getKey()), "Project-" + entry.getKey()));
            row.put("coverage", coverage);
            row.put("lastRun", toIso(latest));
            row.put("pass", pass);
            row.put("fail", fail);
            row.put("skip", skip);
            return row;
        }).collect(Collectors.toList());

        List<Map<String, Object>> defectLifecycle = cases.stream()
                .filter(item -> Objects.equals(item.getStatus(), 4) || Objects.equals(item.getStatus(), 5) || Objects.equals(item.getStatus(), 2))
                .sorted(Comparator.comparing(TestCase::getUpdateTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(20)
                .map(item -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", item.getId());
                    row.put("title", safeText(item.getTitle(), "未命名缺陷"));
                    row.put("state", defectState(item.getStatus()));
                    row.put("severity", severity(item.getSeverity()));
                    row.put("age", daysBetween(item.getCreateTime(), LocalDateTime.now()));
                    return row;
                }).collect(Collectors.toList());

        long failCount = cases.stream().filter(item -> Objects.equals(item.getStatus(), 4)).count();
        Map<String, Object> releaseGate = new LinkedHashMap<>();
        releaseGate.put("sprintId", 0);
        releaseGate.put("decision", failCount > 0 ? "block" : "pending");
        releaseGate.put("blockers", failCount > 0 ? List.of("存在失败测试用例，需回归验证") : List.of());

        List<Map<String, Object>> aiQueue = cases.stream()
                .filter(item -> item.getPriority() != null && item.getPriority() >= 3)
                .filter(item -> Objects.equals(item.getStatus(), 1) || Objects.equals(item.getStatus(), 2) || Objects.equals(item.getStatus(), 5))
                .limit(20)
                .map(item -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", item.getId());
                    row.put("suggestedCase", safeText(item.getTitle(), "补充关键路径用例"));
                    row.put("confidence", 0.8d);
                    row.put("awaitingHumanReview", true);
                    return row;
                }).collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("testMatrix", testMatrix);
        result.put("defectLifecycle", defectLifecycle);
        result.put("releaseGate", releaseGate);
        result.put("aiTestQueue", aiQueue);
        return result;
    }

    @Override
    public Map<String, Object> getAuditorTimeline(Long userId) {
        Long orgId = resolveOrgId(userId);
        List<AuditLog> logs = auditLogMapper.selectList(new LambdaQueryWrapper<AuditLog>()
                .eq(AuditLog::getOrganizationId, orgId)
                .orderByDesc(AuditLog::getOccurredAt)
                .last("LIMIT " + MAX_ROWS));

        List<Map<String, Object>> changes = logs.stream().limit(30).map(log -> {
            int riskScore = computeRiskScore(log);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", log.getAuditId());
            item.put("projectId", 0L);
            item.put("actor", resolveUserName(log.getActorId()));
            item.put("action", safeText(log.getAction(), "UNKNOWN"));
            item.put("before", Map.of());
            item.put("after", Map.of("result", safeText(log.getResult(), "UNKNOWN")));
            item.put("timestamp", toIso(log.getOccurredAt()));
            item.put("riskScore", riskScore);
            return item;
        }).collect(Collectors.toList());

        List<Map<String, Object>> flagged = changes.stream()
                .filter(item -> ((Integer) item.get("riskScore")) >= 70)
                .limit(20)
                .map(item -> {
                    Map<String, Object> flaggedItem = new LinkedHashMap<>();
                    flaggedItem.put("id", item.get("id"));
                    flaggedItem.put("reason", "高风险操作需要复核");
                    flaggedItem.put("flaggedAt", item.get("timestamp"));
                    flaggedItem.put("followUpRequired", true);
                    return flaggedItem;
                })
                .collect(Collectors.toList());

        long highRiskCount = changes.stream().filter(item -> ((Integer) item.get("riskScore")) >= 70).count();
        String policyStatus = highRiskCount == 0 ? "pass" : (highRiskCount > 10 ? "fail" : "warning");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("changes", changes);
        result.put("flaggedItems", flagged);
        result.put("policyMatrix", List.of(
                Map.of("policy", "Least Privilege", "compliance", policyStatus),
                Map.of("policy", "Audit Retention", "compliance", "pass")
        ));
        return result;
    }

    /**
     * 解析用户所属组织 ID，用于多租户数据隔离。
     * 用户未关联组织时回退到默认组织 1L。
     */
    private Long resolveOrgId(Long userId) {
        User user = userService.getById(userId);
        if (user != null && user.getOrganizationId() != null) {
            return user.getOrganizationId();
        }
        return 1L;
    }

    private List<Project> visibleProjects(Long userId) {
        List<Project> owned = projectMapper.selectList(new LambdaQueryWrapper<Project>()
                .eq(Project::getOwnerId, userId)
                .eq(Project::getDeleted, false)
                .last("LIMIT " + MAX_ROWS));
        List<Long> memberProjectIds = projectMemberMapper.findByUserId(userId).stream()
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .map(item -> item.getProjectId())
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (!memberProjectIds.isEmpty()) {
            List<Project> memberProjects = projectMapper.selectBatchIds(memberProjectIds).stream()
                    .filter(item -> item != null && !Boolean.TRUE.equals(item.getDeleted()))
                    .collect(Collectors.toList());
            owned.addAll(memberProjects);
        }
        return owned.stream().collect(Collectors.toMap(Project::getId, p -> p, (a, b) -> a, LinkedHashMap::new))
                .values().stream().collect(Collectors.toList());
    }

    private String resolveUserName(Long userId) {
        if (userId == null) {
            return "unknown";
        }
        User user = userService.getById(userId);
        if (user == null) {
            return "user-" + userId;
        }
        if (user.getRealName() != null && !user.getRealName().isBlank()) {
            return user.getRealName();
        }
        return safeText(user.getUsername(), "user-" + userId);
    }

    private List<String> resolveReviewerList(Long reviewerId) {
        if (reviewerId == null) {
            return List.of();
        }
        return List.of(resolveUserName(reviewerId));
    }

    private String taskStatus(Integer status) {
        if (status == null) {
            return "todo";
        }
        return switch (status) {
            case 1 -> "in-progress";
            case 2 -> "review";
            case 3 -> "done";
            case 4 -> "cancelled";
            case 5 -> "blocked";
            default -> "todo";
        };
    }

    private String priorityLabel(Integer priority) {
        if (priority == null) {
            return "MEDIUM";
        }
        return switch (priority) {
            case 1 -> "LOW";
            case 3 -> "HIGH";
            case 4 -> "CRITICAL";
            default -> "MEDIUM";
        };
    }

    private String changeState(String status) {
        if (status == null) {
            return "open";
        }
        String normalized = status.toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "REJECTED" -> "changes-requested";
            case "APPROVED", "IMPLEMENTED" -> "approved";
            case "CLOSED" -> "merged";
            default -> "open";
        };
    }

    private String severity(Integer level) {
        if (level == null || level <= 1) {
            return "low";
        }
        if (level == 2) {
            return "med";
        }
        return level >= 4 ? "critical" : "high";
    }

    private int computeRiskScore(AuditLog log) {
        int score = 30;
        String action = safeText(log.getAction(), "").toLowerCase(Locale.ROOT);
        if (action.contains("permission") || action.contains("role")) {
            score += 30;
        }
        if ("FAIL".equalsIgnoreCase(log.getResult()) || "ERROR".equalsIgnoreCase(log.getResult())) {
            score += 30;
        }
        if (log.getErrorCode() != null && !log.getErrorCode().isBlank()) {
            score += 10;
        }
        return Math.min(score, 100);
    }

    private double calculateAgentUptime(Long orgId) {
        List<AuditLog> latest = auditLogMapper.selectList(new LambdaQueryWrapper<AuditLog>()
                .eq(AuditLog::getOrganizationId, orgId)
                .orderByDesc(AuditLog::getOccurredAt)
                .last("LIMIT 100"));
        if (latest.isEmpty()) {
            return 99.0d;
        }
        long total = latest.size();
        long success = latest.stream().filter(item -> "SUCCESS".equalsIgnoreCase(item.getResult())).count();
        double ratio = success * 100.0d / total;
        return Math.round((95.0d + ratio * 0.05d) * 10d) / 10d;
    }

    private String deriveTopic(UserEvent event) {
        if (event == null || event.getEventName() == null || event.getEventName().isBlank()) {
            return null;
        }
        String eventName = event.getEventName().toLowerCase(Locale.ROOT);
        if (eventName.contains("feedback")) {
            return "用户反馈";
        }
        if (eventName.contains("bug") || eventName.contains("error")) {
            return "稳定性问题";
        }
        if (eventName.contains("approval")) {
            return "审批流程";
        }
        return event.getEventName();
    }

    private Map<String, Object> pipelineStage(String stage, String status, Integer durationMs) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("stage", stage);
        row.put("status", status);
        if (durationMs != null) {
            row.put("durationMs", durationMs);
        }
        return row;
    }

    private int daysBetween(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            return 0;
        }
        return (int) Math.max(0, Duration.between(start, end).toDays());
    }

    private String defectState(Integer status) {
        if (status == null) {
            return "new";
        }
        return switch (status) {
            case 1 -> "new";
            case 2 -> "in-progress";
            case 3 -> "verified";
            case 4 -> "reopened";
            case 5 -> "blocked";
            case 6 -> "closed";
            default -> "new";
        };
    }

    private Long safeLong(Long value, Long fallback) {
        return value == null ? fallback : value;
    }

    private String safeText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String toIso(LocalDateTime value) {
        return value == null ? null : value.toString();
    }
}
