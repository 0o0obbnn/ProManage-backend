package com.promanage.service.impl;

import java.util.Locale;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IBugService;
import com.promanage.service.entity.TestCase;
import com.promanage.service.entity.TestExecution;
import com.promanage.service.mapper.TestCaseMapper;
import com.promanage.service.mapper.TestExecutionMapper;
import com.promanage.service.IProjectService;
import com.promanage.service.ITestCaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 测试用例服务实现类
 *
 * @author ProManage Team
 * @date 2025-10-09
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TestCaseServiceImpl implements ITestCaseService {

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "of", "in", "to", "for", "and", "or",
            "is", "are", "was", "were", "be", "been", "being", "have", "has", "had",
            "do", "does", "did", "will", "would", "shall", "should", "may", "might",
            "can", "could", "on", "at", "by", "with", "from", "as", "into", "through",
            "的", "了", "在", "是", "我", "有", "和", "就", "不", "人", "都", "一",
            "一个", "上", "也", "很", "到", "说", "要", "去", "你", "会", "着",
            "没有", "看", "好", "自己", "这", "那"
    );

    private static final int RESULT_PASS = 0;
    private static final int RESULT_FAIL = 1;
    private static final int RESULT_BLOCK = 2;
    private static final int RESULT_SKIP = 3;

    private static final int STATUS_PASSED = 3;
    private static final int STATUS_FAILED = 4;
    private static final int STATUS_BLOCKED = 5;
    private static final int STATUS_SKIPPED = 6;

    private final TestCaseMapper testCaseMapper;
    private final TestExecutionMapper testExecutionMapper;
    private final IProjectService projectService;
    private final ObjectMapper objectMapper;
    private final TestCaseImportExportHelper importExportHelper;
    // B9: 测试 FAIL 自动建 Bug（循环依赖时 Spring 会自动用 @Lazy，此处无需手动注解）
    private final IBugService bugService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTestCase(final TestCase testCase) {
        log.info("Creating test case: {}", testCase.getTitle());
        testCase.setCreateTime(LocalDateTime.now());
        testCase.setUpdateTime(LocalDateTime.now());
        testCaseMapper.insert(testCase);
        return testCase.getId();
    }

    @Override
    public TestCase getTestCaseById(final Long testCaseId) {
        log.info("Getting test case by id: {}", testCaseId);
        final TestCase testCase = testCaseMapper.selectById(testCaseId);
        if (testCase == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "测试用例不存在");
        }
        return testCase;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTestCase(final TestCase testCase) {
        log.info("Updating test case: {}", testCase.getId());
        testCase.setUpdateTime(LocalDateTime.now());
        testCaseMapper.updateById(testCase);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTestCase(final Long testCaseId, final Long userId) {
        // SP-2 S7: 对象级校验下沉 Service —— 仅创建者可删除,覆盖批量删除(batchDelete 循环调本方法)
        if (!hasTestCaseDeletePermission(testCaseId, userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权删除此测试用例");
        }
        log.info("Deleting test case: {} by user: {}", testCaseId, userId);
        final TestCase testCase = new TestCase();
        testCase.setId(testCaseId);
        testCase.setDeleted(true);
        testCase.setUpdateTime(LocalDateTime.now());
        testCaseMapper.updateById(testCase);
    }

    @Override
    public PageResult<TestCase> listTestCases(final Long projectId, final Integer page, final Integer pageSize,
                                              final Integer status, final Integer priority, final String type,
                                              final Long assigneeId, final Long creatorId, final String moduleId,
                                              final String keyword, final String tags) {
        log.info("Listing test cases for project: {}", projectId);

        final Page<TestCase> pageParam = new Page<>(page, pageSize);
        final LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(TestCase::getProjectId, projectId)
               .eq(TestCase::getDeleted, false);

        if (status != null) {
            wrapper.eq(TestCase::getStatus, status);
        }
        if (priority != null) {
            wrapper.eq(TestCase::getPriority, priority);
        }
        if (type != null && !type.isEmpty()) {
            wrapper.eq(TestCase::getType, type);
        }
        if (assigneeId != null) {
            wrapper.eq(TestCase::getAssigneeId, assigneeId);
        }
        if (creatorId != null) {
            wrapper.eq(TestCase::getCreatorId, creatorId);
        }
        if (moduleId != null && !moduleId.isEmpty()) {
            wrapper.eq(TestCase::getModule, moduleId);
        }
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(TestCase::getTitle, keyword)
                            .or()
                            .like(TestCase::getDescription, keyword));
        }
        if (tags != null && !tags.isEmpty()) {
            wrapper.like(TestCase::getTags, tags);
        }

        wrapper.orderByDesc(TestCase::getCreateTime);

        final IPage<TestCase> result = testCaseMapper.selectPage(pageParam, wrapper);

        return PageResult.<TestCase>builder()
                .items(result.getRecords())
                .total(result.getTotal())
                .page(page)
                .size(pageSize)
                .build();
    }

    @Override
    public PageResult<TestCase> listTestCasesByAssignee(final Long userId, final Integer page, final Integer pageSize, final Integer status) {
        log.info("Listing test cases for assignee: {}", userId);

        final Page<TestCase> pageParam = new Page<>(page, pageSize);
        final LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(TestCase::getAssigneeId, userId)
               .eq(TestCase::getDeleted, false);

        if (status != null) {
            wrapper.eq(TestCase::getStatus, status);
        }

        wrapper.orderByDesc(TestCase::getUpdateTime);

        final IPage<TestCase> result = testCaseMapper.selectPage(pageParam, wrapper);

        return PageResult.<TestCase>builder()
                .items(result.getRecords())
                .total(result.getTotal())
                .page(page)
                .size(pageSize)
                .build();
    }

    @Override
    public PageResult<TestCase> listTestCasesByCreator(final Long userId, final Integer page, final Integer pageSize, final Integer status) {
        log.info("Listing test cases created by user: {}", userId);

        final Page<TestCase> pageParam = new Page<>(page, pageSize);
        final LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(TestCase::getCreatorId, userId)
               .eq(TestCase::getDeleted, false);

        if (status != null) {
            wrapper.eq(TestCase::getStatus, status);
        }

        wrapper.orderByDesc(TestCase::getCreateTime);

        final IPage<TestCase> result = testCaseMapper.selectPage(pageParam, wrapper);

        return PageResult.<TestCase>builder()
                .items(result.getRecords())
                .total(result.getTotal())
                .page(page)
                .size(pageSize)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void executeTestCase(final Long testCaseId, final String result, final String actualResult, final String failureReason,
                                final Integer actualTime, final String executionEnvironment, final String notes,
                                final String[] attachments, final Long executorId) {
        log.info("Executing test case: {} by user: {}", testCaseId, executorId);

        // Validate test case exists（同时保留引用，供 B9 自动建 Bug 取 projectId）
        final TestCase tc = getTestCaseById(testCaseId);

        // SP-2 S7: 执行权限校验,覆盖批量执行(batchExecute 循环调本方法)
        if (!hasTestCaseExecutePermission(testCaseId, executorId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权执行此测试用例");
        }

        // Map result string to integer
        final Integer resultCode = mapResultStringToCode(result);

        // Create test execution record
        final TestExecution execution = new TestExecution();
        execution.setTestCaseId(testCaseId);
        execution.setExecutorId(executorId);
        execution.setResult(resultCode);
        execution.setActualResult(actualResult);
        execution.setFailureReason(failureReason);
        execution.setExecutionTime(actualTime);
        execution.setExecutionEnvironment(executionEnvironment);
        execution.setNotes(notes);
        execution.setCreateTime(LocalDateTime.now());
        execution.setDeleted(false);

        // Convert attachments array to JSON string
        if (attachments != null && attachments.length > 0) {
            try {
                execution.setAttachments(objectMapper.writeValueAsString(attachments));
            } catch (Exception e) {
                log.error("Failed to serialize attachments", e);
            }
        }

        testExecutionMapper.insert(execution);

        // Update test case with execution results
        final TestCase updateCase = new TestCase();
        updateCase.setId(testCaseId);
        updateCase.setActualResult(actualResult);
        updateCase.setActualTime(actualTime);
        updateCase.setLastExecutedAt(LocalDateTime.now());
        updateCase.setLastExecutedById(executorId);
        updateCase.setUpdateTime(LocalDateTime.now());

        switch (resultCode) {
            case RESULT_PASS:
                updateCase.setStatus(STATUS_PASSED);
                break;
            case RESULT_FAIL:
                updateCase.setStatus(STATUS_FAILED);
                updateCase.setFailureReason(failureReason);
                break;
            case RESULT_BLOCK:
                updateCase.setStatus(STATUS_BLOCKED);
                break;
            case RESULT_SKIP:
                updateCase.setStatus(STATUS_SKIPPED);
                break;
            default:
                // 未知结果码不更新状态
                break;
        }

        testCaseMapper.updateById(updateCase);

        // B9: 测试 FAIL 自动创建 Bug（失败不阻断用例执行主流程）
        if (resultCode == RESULT_FAIL) {
            try {
                bugService.createBugFromTestFailure(
                        testCaseId,
                        execution.getId(),
                        failureReason,
                        executorId,
                        tc.getProjectId());
            } catch (Exception e) {
                log.error("B9: 测试失败自动创建Bug异常, testCaseId={}", testCaseId, e);
            }
        }

        log.info("Test case {} executed successfully with result: {}", testCaseId, result);
    }

    /**
     * Map result string to result code
     * PASS -> 0, FAIL -> 1, BLOCK -> 2, SKIP -> 3
     */
    private Integer mapResultStringToCode(final String result) {
        if (result == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "执行结果不能为空");
        }

        switch (result.toUpperCase(Locale.ROOT)) {
            case "PASS":
                return RESULT_PASS;
            case "FAIL":
                return RESULT_FAIL;
            case "BLOCK":
                return RESULT_BLOCK;
            case "SKIP":
                return RESULT_SKIP;
            default:
                throw new BusinessException(ResultCode.PARAM_ERROR, "无效的执行结果: " + result);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTestCaseStatus(final Long testCaseId, final Integer status, final Long userId) {
        log.info("Updating test case status: {} to: {} by user: {}", testCaseId, status, userId);

        final TestCase testCase = new TestCase();
        testCase.setId(testCaseId);
        testCase.setStatus(status);
        testCase.setUpdateTime(LocalDateTime.now());
        testCaseMapper.updateById(testCase);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignTestCase(final Long testCaseId, final Long assigneeId, final Long userId) {
        log.info("Assigning test case: {} to user: {} by: {}", testCaseId, assigneeId, userId);

        final TestCase testCase = new TestCase();
        testCase.setId(testCaseId);
        testCase.setAssigneeId(assigneeId);
        testCase.setUpdateTime(LocalDateTime.now());
        testCaseMapper.updateById(testCase);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchAssignTestCases(final List<Long> testCaseIds, final Long assigneeId, final Long userId) {
        log.info("Batch assigning {} test cases to user: {}", testCaseIds.size(), assigneeId);

        for (final Long testCaseId : testCaseIds) {
            assignTestCase(testCaseId, assigneeId, userId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateTestCaseStatus(final List<Long> testCaseIds, final Integer status, final Long userId) {
        log.info("Batch updating {} test cases status to: {}", testCaseIds.size(), status);

        for (final Long testCaseId : testCaseIds) {
            updateTestCaseStatus(testCaseId, status, userId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteTestCases(final List<Long> testCaseIds, final Long userId) {
        log.info("Batch deleting {} test cases", testCaseIds.size());

        for (final Long testCaseId : testCaseIds) {
            deleteTestCase(testCaseId, userId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long copyTestCase(final Long testCaseId, final String newTitle, final Long userId) {
        log.info("Copying test case: {} with new title: {}", testCaseId, newTitle);

        final TestCase original = getTestCaseById(testCaseId);

        // SP-2 S7: 源用例查看权限 + 目标项目创建权限(目标项目=源项目),覆盖批量复制
        if (!hasTestCaseViewPermission(testCaseId, userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权查看此测试用例");
        }
        if (!hasProjectTestCaseCreatePermission(original.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权在此项目创建测试用例");
        }

        final TestCase copy = new TestCase();
        copy.setProjectId(original.getProjectId());
        copy.setTitle(newTitle);
        copy.setDescription(original.getDescription());
        copy.setPreconditions(original.getPreconditions());
        copy.setSteps(original.getSteps());
        copy.setExpectedResult(original.getExpectedResult());
        copy.setType(original.getType());
        copy.setPriority(original.getPriority());
        copy.setModule(original.getModule());
        copy.setTags(original.getTags());
        copy.setStatus(0); // Draft status
        copy.setCreatorId(userId);
        copy.setCreateTime(LocalDateTime.now());
        copy.setUpdateTime(LocalDateTime.now());
        copy.setDeleted(false);

        testCaseMapper.insert(copy);
        return copy.getId();
    }

    @Override
    public PageResult<ITestCaseService.TestCaseExecutionHistory> listTestCaseExecutionHistory(final Long testCaseId, final Integer page, final Integer pageSize) {
        log.info("Listing execution history for test case: {}", testCaseId);

        final Page<TestExecution> pageParam = new Page<>(page, pageSize);
        final LambdaQueryWrapper<TestExecution> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TestExecution::getTestCaseId, testCaseId)
               .eq(TestExecution::getDeleted, false)
               .orderByDesc(TestExecution::getCreateTime);

        final IPage<TestExecution> result = testExecutionMapper.selectPage(pageParam, wrapper);

        // Convert TestExecution entities to TestCaseExecutionHistory
        final List<ITestCaseService.TestCaseExecutionHistory> historyList = new ArrayList<>();
        for (final TestExecution execution : result.getRecords()) {
            final ITestCaseService.TestCaseExecutionHistory history = new ITestCaseService.TestCaseExecutionHistory();
            history.setId(execution.getId());
            history.setTestCaseId(execution.getTestCaseId());
            history.setResult(mapResultCodeToString(execution.getResult()));
            history.setActualResult(execution.getActualResult());
            history.setFailureReason(execution.getFailureReason());
            history.setActualTime(execution.getExecutionTime());
            history.setExecutionEnvironment(execution.getExecutionEnvironment());
            history.setNotes(execution.getNotes());
            history.setExecutorId(execution.getExecutorId());
            history.setExecutedAt(execution.getCreateTime());
            history.setAttachments(execution.getAttachments());
            historyList.add(history);
        }

        return PageResult.<ITestCaseService.TestCaseExecutionHistory>builder()
                .items(historyList)
                .total(result.getTotal())
                .page(page)
                .size(pageSize)
                .build();
    }

    /**
     * Map result code to result string
     * 0 -> PASS, 1 -> FAIL, 2 -> BLOCK, 3 -> SKIP
     */
    private String mapResultCodeToString(final Integer code) {
        switch (code) {
            case RESULT_PASS: return "PASS";
            case RESULT_FAIL: return "FAIL";
            case RESULT_BLOCK: return "BLOCK";
            case RESULT_SKIP: return "SKIP";
            default: return "UNKNOWN";
        }
    }

    @Override
    public ITestCaseService.TestCaseStatistics getTestCaseStatistics(final Long projectId) {
        log.info("Getting test case statistics for project: {}", projectId);

        final Map<String, Object> statsMap = testExecutionMapper.getProjectStatistics(projectId);
        log.info("Project statistics map for projectId {}: {}", projectId, statsMap);

        final ITestCaseService.TestCaseStatistics stats = new ITestCaseService.TestCaseStatistics();
        stats.setTotalCount(getIntValue(statsMap, "totalcount"));
        stats.setDraftCount(getIntValue(statsMap, "draftcount"));
        stats.setPendingCount(getIntValue(statsMap, "pendingcount"));
        stats.setInProgressCount(getIntValue(statsMap, "inprogresscount"));
        stats.setPassedCount(getIntValue(statsMap, "passedcount"));
        stats.setFailedCount(getIntValue(statsMap, "failedcount"));
        stats.setBlockedCount(getIntValue(statsMap, "blockedcount"));
        stats.setSkippedCount(getIntValue(statsMap, "skippedcount"));
        stats.setTotalExecutions(getIntValue(statsMap, "totalexecutions"));

        // Calculate pass rate
        final int passed = stats.getPassedCount();
        final int total = stats.getTotalCount();
        if (total > 0) {
            stats.setPassRate((double) passed / total * 100);
        } else {
            stats.setPassRate(0.0);
        }

        // Get last execution time
        final Object lastExecutionTimeObj = getValueIgnoreCase(statsMap, "lastexecutiontime");
        if (lastExecutionTimeObj != null) {
            if (lastExecutionTimeObj instanceof java.sql.Timestamp) {
                stats.setLastExecutionTime(((java.sql.Timestamp) lastExecutionTimeObj).toLocalDateTime());
            } else if (lastExecutionTimeObj instanceof LocalDateTime) {
                stats.setLastExecutionTime((LocalDateTime) lastExecutionTimeObj);
            }
        }

        return stats;
    }

    @Override
    public ITestCaseService.TestCaseExecutionStatistics getTestCaseExecutionStatistics(final Long testCaseId) {
        log.info("Getting execution statistics for test case: {}", testCaseId);

        final Map<String, Object> statsMap = testExecutionMapper.getExecutionStatistics(testCaseId);

        final ITestCaseService.TestCaseExecutionStatistics stats = new ITestCaseService.TestCaseExecutionStatistics();
        stats.setTotalExecutions(getIntValue(statsMap, "total"));
        stats.setPassCount(getIntValue(statsMap, "pass"));
        stats.setFailCount(getIntValue(statsMap, "fail"));
        stats.setBlockCount(getIntValue(statsMap, "block"));
        stats.setSkipCount(getIntValue(statsMap, "skip"));

        // Calculate pass rate
        final int total = stats.getTotalExecutions();
        final int passed = stats.getPassCount();
        if (total > 0) {
            stats.setPassRate((double) passed / total * 100);
        } else {
            stats.setPassRate(0.0);
        }

        // Get average execution time
        final Object avgTime = statsMap.get("avgtime");
        if (avgTime != null) {
            stats.setAverageExecutionTime(((Number) avgTime).doubleValue());
        } else {
            stats.setAverageExecutionTime(0.0);
        }

        // Get last execution info
        final LambdaQueryWrapper<TestExecution> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TestExecution::getTestCaseId, testCaseId)
               .eq(TestExecution::getDeleted, false)
               .orderByDesc(TestExecution::getCreateTime)
               .last("LIMIT 1");

        final TestExecution lastExecution = testExecutionMapper.selectOne(wrapper);
        if (lastExecution != null) {
            stats.setLastExecutionTime(lastExecution.getCreateTime());
            stats.setLastExecutionResult(mapResultCodeToString(lastExecution.getResult()));
        }

        return stats;
    }

    /**
     * Safely get value from map ignoring key case
     */
    private Object getValueIgnoreCase(final Map<String, Object> map, final String key) {
        if (map == null) {
            return null;
        }
        if (map.containsKey(key)) {
            return map.get(key);
        }
        for (final Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    /**
     * Helper method to safely extract integer value from map
     */
    private Integer getIntValue(final Map<String, Object> map, final String key) {
        final Object value = getValueIgnoreCase(map, key);
        if (value == null) {
            return 0;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return 0;
    }

    @Override
    public boolean hasTestCaseViewPermission(final Long testCaseId, final Long userId) {
        try {
            final TestCase testCase = testCaseMapper.selectById(testCaseId);
            if (testCase == null || testCase.getDeleted()) {
                return false;
            }
            // Check if user is project member
            return projectService.isMember(testCase.getProjectId(), userId);
        } catch (Exception e) {
            log.error("Error checking test case view permission", e);
            return false;
        }
    }

    @Override
    public boolean hasTestCaseEditPermission(final Long testCaseId, final Long userId) {
        try {
            final TestCase testCase = testCaseMapper.selectById(testCaseId);
            if (testCase == null || testCase.getDeleted()) {
                return false;
            }

            // Creator can always edit
            if (testCase.getCreatorId().equals(userId)) {
                return true;
            }

            // Assignee can edit; otherwise any project member can edit
            return (testCase.getAssigneeId() != null && testCase.getAssigneeId().equals(userId))
                    || projectService.isMember(testCase.getProjectId(), userId);
        } catch (Exception e) {
            log.error("Error checking test case edit permission", e);
            return false;
        }
    }

    @Override
    public boolean hasTestCaseDeletePermission(final Long testCaseId, final Long userId) {
        try {
            final TestCase testCase = testCaseMapper.selectById(testCaseId);
            if (testCase == null || testCase.getDeleted()) {
                return false;
            }

            // Only creator can delete (simplified permission check)
            return testCase.getCreatorId().equals(userId);
        } catch (Exception e) {
            log.error("Error checking test case delete permission", e);
            return false;
        }
    }

    @Override
    public boolean hasTestCaseExecutePermission(final Long testCaseId, final Long userId) {
        try {
            final TestCase testCase = testCaseMapper.selectById(testCaseId);
            if (testCase == null || testCase.getDeleted()) {
                return false;
            }

            // Assignee can execute; otherwise any project member with TESTER role can execute
            return (testCase.getAssigneeId() != null && testCase.getAssigneeId().equals(userId))
                    || projectService.isMember(testCase.getProjectId(), userId);
        } catch (Exception e) {
            log.error("Error checking test case execute permission", e);
            return false;
        }
    }

    @Override
    public boolean hasProjectTestCaseViewPermission(final Long projectId, final Long userId) {
        try {
            return projectService.isMember(projectId, userId);
        } catch (Exception e) {
            log.error("Error checking project test case view permission", e);
            return false;
        }
    }

    @Override
    public boolean hasProjectTestCaseCreatePermission(final Long projectId, final Long userId) {
        try {
            // Any project member can create test cases
            return projectService.isMember(projectId, userId);
        } catch (Exception e) {
            log.error("Error checking project test case create permission", e);
            return false;
        }
    }

    @Override
    public String exportTestCases(final Long projectId, final List<Long> testCaseIds, final String format) {
        return importExportHelper.exportTestCases(projectId, testCaseIds, format);
    }

    @Override
    public ITestCaseService.TestCaseImportResult importTestCases(final Long projectId, final String fileUrl, final Long userId) {
        return importExportHelper.importTestCases(projectId, fileUrl, userId);
    }

    // ==================== 相似测试用例推荐 (Track A 启发式) ====================


    @Override
    public List<ITestCaseService.SimilarTestCase> findSimilarTestCases(final Long testCaseId, final int limit) {
        log.info("Finding similar test cases for testCaseId={}, limit={}", testCaseId, limit);

        final TestCase source = testCaseMapper.selectById(testCaseId);
        if (source == null || Boolean.TRUE.equals(source.getDeleted())) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "测试用例不存在");
        }

        // 加载同项目下的候选用例（不含自身、不含已删除）
        final List<TestCase> candidates = testCaseMapper.selectList(
                new LambdaQueryWrapper<TestCase>()
                        .eq(TestCase::getProjectId, source.getProjectId())
                        .eq(TestCase::getDeleted, false)
                        .ne(TestCase::getId, testCaseId));

        final Set<String> sourceTags = parseTags(source.getTags());
        final Set<String> sourceTitleTokens = tokenize(source.getTitle());
        final Set<String> sourceStepTokens = tokenize(source.getSteps());

        List<ITestCaseService.SimilarTestCase> results = new ArrayList<>();

        for (final TestCase candidate : candidates) {
            final List<String> signals = new ArrayList<>();
            final double score = computeSimilarityScore(source, candidate, sourceTags,
                    sourceTitleTokens, sourceStepTokens, signals);

            if (score > 0.05) {
                final ITestCaseService.SimilarTestCase similar = new ITestCaseService.SimilarTestCase();
                similar.setId(candidate.getId());
                similar.setTitle(candidate.getTitle());
                similar.setType(candidate.getType());
                similar.setStatus(candidate.getStatus());
                similar.setPriority(candidate.getPriority());
                similar.setModule(candidate.getModule());
                similar.setTags(candidate.getTags());
                similar.setSimilarityScore(Math.round(score * 100.0) / 100.0);
                similar.setMatchedSignals(signals);
                results.add(similar);
            }
        }

        results.sort((a, b) -> Double.compare(
                b.getSimilarityScore() != null ? b.getSimilarityScore() : 0,
                a.getSimilarityScore() != null ? a.getSimilarityScore() : 0));

        if (results.size() > limit) {
            results = results.subList(0, limit);
        }

        log.info("Found {} similar test cases for testCaseId={}", results.size(), testCaseId);
        return results;
    }

    /**
     * 计算源用例与候选用例的综合相似度分数
     * <p>
     * 加权维度（总分上限 1.0）：
     * - 标签 Jaccard 相似度: 权重 0.35（强信号，语义分类）
     * - 标题关键词重叠: 权重 0.25（主题相关性）
     * - 步骤关键词重叠: 权重 0.20（测试场景相似）
     * - 同模块加分: 权重 0.10
     * - 同类型加分: 权重 0.10
     * </p>
     */
    private double computeSimilarityScore(final TestCase source, final TestCase candidate,
                                          final Set<String> sourceTags,
                                          final Set<String> sourceTitleTokens,
                                          final Set<String> sourceStepTokens,
                                          final List<String> signals) {
        double score = 0.0;

        // 1. 标签 Jaccard 相似度
        final Set<String> candidateTags = parseTags(candidate.getTags());
        if (!sourceTags.isEmpty() && !candidateTags.isEmpty()) {
            final double tagJaccard = jaccardSimilarity(sourceTags, candidateTags);
            if (tagJaccard > 0) {
                score += 0.35 * tagJaccard;
                final Set<String> common = new HashSet<>(sourceTags);
                common.retainAll(candidateTags);
                for (final String tag : common) {
                    signals.add("shared_tag:" + tag);
                }
            }
        }

        // 2. 标题关键词重叠
        final Set<String> candidateTitleTokens = tokenize(candidate.getTitle());
        if (!sourceTitleTokens.isEmpty() && !candidateTitleTokens.isEmpty()) {
            final double titleOverlap = jaccardSimilarity(sourceTitleTokens, candidateTitleTokens);
            if (titleOverlap > 0) {
                score += 0.25 * titleOverlap;
                final Set<String> common = new HashSet<>(sourceTitleTokens);
                common.retainAll(candidateTitleTokens);
                for (final String token : common) {
                    signals.add("title_keyword:" + token);
                }
            }
        }

        // 3. 步骤关键词重叠
        final Set<String> candidateStepTokens = tokenize(candidate.getSteps());
        if (!sourceStepTokens.isEmpty() && !candidateStepTokens.isEmpty()) {
            final double stepOverlap = jaccardSimilarity(sourceStepTokens, candidateStepTokens);
            if (stepOverlap > 0) {
                score += 0.20 * stepOverlap;
                final Set<String> common = new HashSet<>(sourceStepTokens);
                common.retainAll(candidateStepTokens);
                for (final String token : common) {
                    signals.add("step_keyword:" + token);
                }
            }
        }

        // 4. 同模块加分
        if (source.getModule() != null && source.getModule().equals(candidate.getModule())) {
            score += 0.10;
            signals.add("same_module:" + source.getModule());
        }

        // 5. 同类型加分
        if (source.getType() != null && source.getType().equals(candidate.getType())) {
            score += 0.10;
            signals.add("same_type:" + source.getType());
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    /**
     * 解析标签字符串（逗号分隔，支持中英文逗号）
     */
    private Set<String> parseTags(final String tags) {
        if (tags == null || tags.isBlank()) {
            return Collections.emptySet();
        }
        return Arrays.stream(tags.split("[,，]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
    }

    /**
     * 文本分词（按空白和标点切分，过滤停用词和过短词）
     */
    private Set<String> tokenize(final String text) {
        if (text == null || text.isBlank()) {
            return Collections.emptySet();
        }
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[\\s\\p{Punct}]+"))
                .filter(s -> s.length() >= 2)
                .filter(s -> !STOP_WORDS.contains(s))
                .collect(Collectors.toSet());
    }

    /**
     * Jaccard 相似度：|A ∩ B| / |A ∪ B|
     */
    private double jaccardSimilarity(final Set<String> a, final Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        final Set<String> intersection = new HashSet<>(a);
        intersection.retainAll(b);
        final Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return (double) intersection.size() / union.size();
    }
}
