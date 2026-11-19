package com.promanage.service.impl;

import java.util.Locale;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TestCase;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.TestCaseMapper;
import com.promanage.service.IAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsServiceImpl implements IAnalyticsService {

    private final DocumentMapper documentMapper;
    private final TaskMapper taskMapper;
    private final TestCaseMapper testCaseMapper;
    private final ProjectMapper projectMapper;

    /** Task status constants */
    private static final int TASK_STATUS_TODO = 0;
    private static final int TASK_STATUS_IN_PROGRESS = 1;
    private static final int TASK_STATUS_REVIEW = 2;
    private static final int TASK_STATUS_DONE = 3;
    private static final int TASK_STATUS_CANCELLED = 4;
    private static final int TASK_STATUS_BLOCKED = 5;

    /** Document status constants */
    private static final int DOC_STATUS_DRAFT = 0;
    private static final int DOC_STATUS_REVIEW = 1;
    private static final int DOC_STATUS_PUBLISHED = 2;
    private static final int DOC_STATUS_ARCHIVED = 3;

    /** Test case status constants */
    private static final int TESTCASE_STATUS_PASSED = 3;

    /** Document types */
    private static final String[] DOC_TYPES = {"PRD", "Design", "API", "Test", "Other"};

    /** Task statuses to iterate for by_status breakdown */
    private static final int[] TASK_STATUSES = {
            TASK_STATUS_TODO, TASK_STATUS_IN_PROGRESS, TASK_STATUS_REVIEW,
            TASK_STATUS_DONE, TASK_STATUS_CANCELLED, TASK_STATUS_BLOCKED
    };

    /** Document statuses to iterate for by_status breakdown */
    private static final int[] DOC_STATUSES = {
            DOC_STATUS_DRAFT, DOC_STATUS_REVIEW, DOC_STATUS_PUBLISHED, DOC_STATUS_ARCHIVED
    };

    private static final Map<Integer, String> TASK_STATUS_LABELS = Map.of(
            TASK_STATUS_TODO, "todo",
            TASK_STATUS_IN_PROGRESS, "in_progress",
            TASK_STATUS_REVIEW, "review",
            TASK_STATUS_DONE, "done",
            TASK_STATUS_CANCELLED, "cancelled",
            TASK_STATUS_BLOCKED, "blocked"
    );

    private static final Map<Integer, String> DOC_STATUS_LABELS = Map.of(
            DOC_STATUS_DRAFT, "draft",
            DOC_STATUS_REVIEW, "review",
            DOC_STATUS_PUBLISHED, "published",
            DOC_STATUS_ARCHIVED, "archived"
    );

    @Override
    public Map<String, Object> getDashboardStats(final Long projectId) {
        final long totalDocuments = countDocuments(projectId);
        final long totalTasks = countTasks(projectId);
        final long totalTestCases = countTestCases(projectId);
        final long doneTasks = countTasksByStatus(projectId, TASK_STATUS_DONE);
        final long openTasks = totalTasks - doneTasks;

        final Map<String, Object> data = new HashMap<>();
        data.put("total_documents", totalDocuments);
        data.put("total_tasks", totalTasks);
        data.put("total_test_cases", totalTestCases);
        data.put("open_tasks", openTasks);
        data.put("done_tasks", doneTasks);
        return data;
    }

    @Override
    public Map<String, Object> getDocumentStats(final Long projectId) {
        final long total = countDocuments(projectId);

        final Map<String, Object> byStatus = new LinkedHashMap<>();
        for (final int status : DOC_STATUSES) {
            final long count = countDocumentsByStatus(projectId, status);
            byStatus.put(DOC_STATUS_LABELS.get(status), count);
        }

        final Map<String, Object> byType = new LinkedHashMap<>();
        for (final String type : DOC_TYPES) {
            final long count = countDocumentsByType(projectId, type);
            byType.put(type.toLowerCase(Locale.ROOT), count);
        }

        final Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("by_status", byStatus);
        data.put("by_type", byType);
        return data;
    }

    @Override
    public Map<String, Object> getTaskStats(final Long projectId) {
        final long total = countTasks(projectId);
        final long done = countTasksByStatus(projectId, TASK_STATUS_DONE);
        final long open = total - done;

        final Map<String, Object> byStatus = new LinkedHashMap<>();
        for (final int status : TASK_STATUSES) {
            final long count = countTasksByStatus(projectId, status);
            byStatus.put(TASK_STATUS_LABELS.get(status), count);
        }

        final Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("open", open);
        data.put("done", done);
        data.put("by_status", byStatus);
        return data;
    }

    @Override
    public Map<String, Object> getTestCaseReusability(final Long projectId) {
        final long total = countTestCases(projectId);
        // Reusability rate = passed test cases / total test cases
        // A passed test case (status=3) is considered "reusable" as it has been validated
        final long passedCount = countTestCasesByStatus(projectId, TESTCASE_STATUS_PASSED);
        double reusableRate = total == 0 ? 0.0 : (double) passedCount / total;

        // Round to 2 decimal places for clean output
        reusableRate = Math.round(reusableRate * 100.0) / 100.0;

        final Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("reusable_rate", reusableRate);
        return data;
    }

    // --- 多租户隔离版（orgId） ---

    /**
     * 解析指定组织下未删除项目的 ID 列表。当 projectId 为空时，用这些 ID 限定统计范围，
     * 避免聚合跨组织的全局数据。组织无项目时返回空列表（统计结果将为 0）。
     */
    private List<Long> orgScopedProjectIds(final Long orgId) {
        return projectMapper.selectList(new LambdaQueryWrapper<Project>()
                        .eq(Project::getOrganizationId, orgId)
                        .eq(Project::getDeleted, false))
                .stream()
                .map(Project::getId)
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, Object> getDashboardStats(final Long projectId, final Long orgId) {
        return doDashboardStats(projectId, orgId);
    }

    @Override
    public Map<String, Object> getDocumentStats(final Long projectId, final Long orgId) {
        return doDocumentStats(projectId, orgId);
    }

    @Override
    public Map<String, Object> getTaskStats(final Long projectId, final Long orgId) {
        return doTaskStats(projectId, orgId);
    }

    @Override
    public Map<String, Object> getTestCaseReusability(final Long projectId, final Long orgId) {
        return doTestCaseReusability(projectId, orgId);
    }

    private Map<String, Object> doDashboardStats(final Long projectId, final Long orgId) {
        final long totalDocuments = countDocuments(projectId, orgId);
        final long totalTasks = countTasks(projectId, orgId);
        final long totalTestCases = countTestCases(projectId, orgId);
        final long doneTasks = countTasksByStatus(projectId, orgId, TASK_STATUS_DONE);
        final long openTasks = totalTasks - doneTasks;

        final Map<String, Object> data = new HashMap<>();
        data.put("total_documents", totalDocuments);
        data.put("total_tasks", totalTasks);
        data.put("total_test_cases", totalTestCases);
        data.put("open_tasks", openTasks);
        data.put("done_tasks", doneTasks);
        return data;
    }

    private Map<String, Object> doDocumentStats(final Long projectId, final Long orgId) {
        final long total = countDocuments(projectId, orgId);

        final Map<String, Object> byStatus = new LinkedHashMap<>();
        for (final int status : DOC_STATUSES) {
            final long count = countDocumentsByStatus(projectId, orgId, status);
            byStatus.put(DOC_STATUS_LABELS.get(status), count);
        }

        final Map<String, Object> byType = new LinkedHashMap<>();
        for (final String type : DOC_TYPES) {
            final long count = countDocumentsByType(projectId, orgId, type);
            byType.put(type.toLowerCase(Locale.ROOT), count);
        }

        final Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("by_status", byStatus);
        data.put("by_type", byType);
        return data;
    }

    private Map<String, Object> doTaskStats(final Long projectId, final Long orgId) {
        final long total = countTasks(projectId, orgId);
        final long done = countTasksByStatus(projectId, orgId, TASK_STATUS_DONE);
        final long open = total - done;

        final Map<String, Object> byStatus = new LinkedHashMap<>();
        for (final int status : TASK_STATUSES) {
            final long count = countTasksByStatus(projectId, orgId, status);
            byStatus.put(TASK_STATUS_LABELS.get(status), count);
        }

        final Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("open", open);
        data.put("done", done);
        data.put("by_status", byStatus);
        return data;
    }

    private Map<String, Object> doTestCaseReusability(final Long projectId, final Long orgId) {
        final long total = countTestCases(projectId, orgId);
        final long passedCount = countTestCasesByStatus(projectId, orgId, TESTCASE_STATUS_PASSED);
        double reusableRate = total == 0 ? 0.0 : (double) passedCount / total;
        reusableRate = Math.round(reusableRate * 100.0) / 100.0;

        final Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("reusable_rate", reusableRate);
        return data;
    }

    // --- Count helpers (org-scoped) ---

    private long countDocuments(final Long projectId, final Long orgId) {
        final LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Document::getProjectId, projectId);
        } else if (orgId != null) {
            wrapper.in(Document::getProjectId, orgProjectIdList(orgId));
        }
        wrapper.eq(Document::getDeleted, false);
        return documentMapper.selectCount(wrapper);
    }

    private long countDocumentsByStatus(final Long projectId, final Long orgId, final int status) {
        final LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Document::getProjectId, projectId);
        } else if (orgId != null) {
            wrapper.in(Document::getProjectId, orgProjectIdList(orgId));
        }
        wrapper.eq(Document::getDeleted, false);
        wrapper.eq(Document::getStatus, status);
        return documentMapper.selectCount(wrapper);
    }

    private long countDocumentsByType(final Long projectId, final Long orgId, final String type) {
        final LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Document::getProjectId, projectId);
        } else if (orgId != null) {
            wrapper.in(Document::getProjectId, orgProjectIdList(orgId));
        }
        wrapper.eq(Document::getDeleted, false);
        wrapper.eq(Document::getType, type);
        return documentMapper.selectCount(wrapper);
    }

    private long countTasks(final Long projectId, final Long orgId) {
        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Task::getProjectId, projectId);
        } else if (orgId != null) {
            wrapper.in(Task::getProjectId, orgProjectIdList(orgId));
        }
        wrapper.eq(Task::getDeleted, false);
        return taskMapper.selectCount(wrapper);
    }

    private long countTasksByStatus(final Long projectId, final Long orgId, final int status) {
        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Task::getProjectId, projectId);
        } else if (orgId != null) {
            wrapper.in(Task::getProjectId, orgProjectIdList(orgId));
        }
        wrapper.eq(Task::getDeleted, false);
        wrapper.eq(Task::getStatus, status);
        return taskMapper.selectCount(wrapper);
    }

    private long countTestCases(final Long projectId, final Long orgId) {
        final LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(TestCase::getProjectId, projectId);
        } else if (orgId != null) {
            wrapper.in(TestCase::getProjectId, orgProjectIdList(orgId));
        }
        wrapper.eq(TestCase::getDeleted, false);
        return testCaseMapper.selectCount(wrapper);
    }

    private long countTestCasesByStatus(final Long projectId, final Long orgId, final int status) {
        final LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(TestCase::getProjectId, projectId);
        } else if (orgId != null) {
            wrapper.in(TestCase::getProjectId, orgProjectIdList(orgId));
        }
        wrapper.eq(TestCase::getDeleted, false);
        wrapper.eq(TestCase::getStatus, status);
        return testCaseMapper.selectCount(wrapper);
    }

    /**
     * 返回指定组织下未删除项目的 ID 列表；若组织无项目则返回一个不可能匹配的占位 ID，
     * 以确保按组织范围统计时结果为 0，避免泄露全局数据。
     */
    private List<Long> orgProjectIdList(final Long orgId) {
        final List<Long> ids = orgScopedProjectIds(orgId);
        return ids.isEmpty() ? List.of(-1L) : ids;
    }

    // --- Count helpers ---
    // TODO: Consider replacing per-status loops with GROUP BY queries for performance

    private long countDocuments(final Long projectId) {
        final LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Document::getProjectId, projectId);
        }
        wrapper.eq(Document::getDeleted, false);
        return documentMapper.selectCount(wrapper);
    }

    private long countDocumentsByStatus(final Long projectId, final int status) {
        final LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Document::getProjectId, projectId);
        }
        wrapper.eq(Document::getDeleted, false);
        wrapper.eq(Document::getStatus, status);
        return documentMapper.selectCount(wrapper);
    }

    private long countDocumentsByType(final Long projectId, final String type) {
        final LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Document::getProjectId, projectId);
        }
        wrapper.eq(Document::getDeleted, false);
        wrapper.eq(Document::getType, type);
        return documentMapper.selectCount(wrapper);
    }

    private long countTasks(final Long projectId) {
        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Task::getProjectId, projectId);
        }
        wrapper.eq(Task::getDeleted, false);
        return taskMapper.selectCount(wrapper);
    }

    private long countTasksByStatus(final Long projectId, final int status) {
        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(Task::getProjectId, projectId);
        }
        wrapper.eq(Task::getDeleted, false);
        wrapper.eq(Task::getStatus, status);
        return taskMapper.selectCount(wrapper);
    }

    private long countTestCases(final Long projectId) {
        final LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(TestCase::getProjectId, projectId);
        }
        wrapper.eq(TestCase::getDeleted, false);
        return testCaseMapper.selectCount(wrapper);
    }

    private long countTestCasesByStatus(final Long projectId, final int status) {
        final LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(TestCase::getProjectId, projectId);
        }
        wrapper.eq(TestCase::getDeleted, false);
        wrapper.eq(TestCase::getStatus, status);
        return testCaseMapper.selectCount(wrapper);
    }
}
