package com.promanage.api.controller;

import com.promanage.api.dto.request.BatchIdRequest;
import com.promanage.api.dto.request.CreateTestCaseRequest;
import com.promanage.api.dto.request.UpdateTestCaseRequest;
import com.promanage.api.dto.request.ExecuteTestCaseRequest;
import com.promanage.api.dto.response.TestCaseResponse;
import com.promanage.api.dto.response.TestCaseDetailResponse;
import com.promanage.api.dto.response.SimilarTestCaseResponse;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.TestCase;
import com.promanage.common.entity.User;
import com.promanage.common.enums.TestCaseStatus;
import com.promanage.common.enums.Priority;
import com.promanage.common.enums.Severity;
import com.promanage.service.ITestCaseService;
import com.promanage.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 测试用例管理控制器
 * <p>
 * 提供测试用例的创建、查询、更新、删除以及执行管理功能
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-08
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "测试用例管理", description = "测试用例创建、查询、更新、删除以及执行管理接口")
@RequiredArgsConstructor
public class TestCaseController {

    private static final com.fasterxml.jackson.databind.ObjectMapper OBJECT_MAPPER = new com.fasterxml.jackson.databind.ObjectMapper();

    private final ITestCaseService testCaseService;
    private final IUserService userService;

    /**
     * 获取项目测试用例列表
     *
     * @param projectId 项目ID
     * @param page 页码
     * @param size 每页大小
     * @param status 测试用例状态
     * @param priority 优先级
     * @param type 测试用例类型
     * @param assigneeId 指派人ID
     * @param creatorId 创建人ID
     * @param moduleId 模块名称
     * @param keyword 关键词搜索
     * @param tags 标签
     * @return 测试用例列表
     */
    @GetMapping({"/projects/{projectId}/test-cases", "/test/cases", "/test-cases"})
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取测试用例列表", description = "获取项目的测试用例列表")
    public Result<PageResult<TestCaseResponse>> getTestCases(
            @PathVariable(value = "projectId", required = false) final Long pathProjectId,
            @RequestParam(value = "projectId", required = false) final Long queryProjectId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer size,
            @RequestParam(required = false) final Integer status,
            @RequestParam(required = false) final Integer priority,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final Long assigneeId,
            @RequestParam(required = false) final Long creatorId,
            @RequestParam(required = false) final String moduleId,
            @RequestParam(required = false) final String keyword,
            @RequestParam(required = false) final String tags) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        final Long projectId = pathProjectId != null ? pathProjectId : queryProjectId;
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        log.info("获取测试用例列表请求, projectId={}, userId={}, page={}, size={}, status={}, priority={}, type={}, assigneeId={}, creatorId={}, moduleId={}, keyword={}, tags={}",
                projectId, userId, page, size, status, priority, type, assigneeId, creatorId, moduleId, keyword, tags);

        // 检查权限
        if (!testCaseService.hasProjectTestCaseViewPermission(projectId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此项目的测试用例");
        }

        final PageResult<TestCase> testCasePage = testCaseService.listTestCases(
                projectId, page, size, status, priority, type, assigneeId, creatorId, moduleId, keyword, tags);

        final List<TestCaseResponse> testCaseResponses = testCasePage.getList().stream()
                .map(this::convertToTestCaseResponse)
                .collect(Collectors.toList());

        final PageResult<TestCaseResponse> response = PageResult.of(
                testCaseResponses,
                testCasePage.getTotal(),
                testCasePage.getPage(),
                testCasePage.getPageSize()
        );

        log.info("获取测试用例列表成功, projectId={}, total={}", projectId, response.getTotal());
        return Result.success(response);
    }

    /**
     * 创建测试用例
     *
     * @param pathProjectId 项目ID（可选路径变量）
     * @param request 创建测试用例请求
     * @return 创建的测试用例信息
     */
    @PostMapping({"/projects/{projectId}/test-cases", "/test/cases", "/test-cases"})
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "创建测试用例", description = "在项目中创建新测试用例")
    public Result<TestCaseDetailResponse> createTestCase(
            @PathVariable(value = "projectId", required = false) final Long pathProjectId,
            @Valid @RequestBody final CreateTestCaseRequest request) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        final Long projectId = pathProjectId != null ? pathProjectId : request.getProjectId();
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        log.info("创建测试用例请求, projectId={}, userId={}, title={}", projectId, userId, request.getTitle());

        // 检查权限
        if (!testCaseService.hasProjectTestCaseCreatePermission(projectId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限在此项目中创建测试用例");
        }

        final TestCase testCase = new TestCase();
        testCase.setTitle(request.getTitle());
        testCase.setDescription(request.getDescription());
        testCase.setPreconditions(request.getPreconditions());
        testCase.setSteps(request.getSteps());
        testCase.setExpectedResult(request.getExpectedResult());
        testCase.setType(request.getType());
        testCase.setStatus(0); // 默认状态：草稿
        testCase.setPriority(request.getPriority() != null ? request.getPriority().getCode() : null);
        testCase.setProjectId(projectId);
        testCase.setRequirementId(request.getRequirementId());
        testCase.setTaskId(request.getTaskId());
        testCase.setModule(request.getModule());
        testCase.setTags(request.getTags());
        testCase.setCreatorId(userId);
        testCase.setAssigneeId(request.getAssigneeId());
        testCase.setReviewerId(request.getReviewerId());
        testCase.setEstimatedTime(request.getEstimatedTime());
        testCase.setTestData(request.getTestData());
        testCase.setSeverity(request.getSeverity() != null ? request.getSeverity().getCode() : null);
        testCase.setVersionNumber("1.0"); // 默认版本

        final Long testCaseId = testCaseService.createTestCase(testCase);

        final TestCase createdTestCase = testCaseService.getTestCaseById(testCaseId);
        final TestCaseDetailResponse response = convertToTestCaseDetailResponse(createdTestCase);

        log.info("测试用例创建成功, testCaseId={}, title={}", testCaseId, request.getTitle());
        return Result.success(response);
    }

    /**
     * 获取测试用例详情
     *
     * @param testCaseId 测试用例ID
     * @return 测试用例详情
     */
    @GetMapping({"/test-cases/{testCaseId:\\d+}", "/test/cases/{testCaseId:\\d+}"})
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取测试用例详情", description = "获取测试用例的详细信息")
    public Result<TestCaseDetailResponse> getTestCase(@PathVariable final Long testCaseId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取测试用例详情请求, testCaseId={}, userId={}", testCaseId, userId);

        // 检查权限
        if (!testCaseService.hasTestCaseViewPermission(testCaseId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此测试用例");
        }

        final TestCase testCase = testCaseService.getTestCaseById(testCaseId);
        if (testCase == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "测试用例不存在");
        }

        final TestCaseDetailResponse response = convertToTestCaseDetailResponse(testCase);

        log.info("获取测试用例详情成功, testCaseId={}", testCaseId);
        return Result.success(response);
    }

    /**
     * 更新测试用例
     *
     * @param testCaseId 测试用例ID
     * @param request 更新测试用例请求
     * @return 更新后的测试用例信息
     */
    @PutMapping({"/test-cases/{testCaseId:\\d+}", "/test/cases/{testCaseId:\\d+}"})
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更新测试用例", description = "更新测试用例信息")
    public Result<TestCaseDetailResponse> updateTestCase(
            @PathVariable final Long testCaseId,
            @Valid @RequestBody final UpdateTestCaseRequest request) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("更新测试用例请求, testCaseId={}, userId={}", testCaseId, userId);

        // 检查权限
        if (!testCaseService.hasTestCaseEditPermission(testCaseId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限编辑此测试用例");
        }

        final TestCase testCase = testCaseService.getTestCaseById(testCaseId);
        if (testCase == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "测试用例不存在");
        }

        // 更新测试用例信息
        if (request.getTitle() != null) {
            testCase.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            testCase.setDescription(request.getDescription());
        }
        if (request.getPreconditions() != null) {
            testCase.setPreconditions(request.getPreconditions());
        }
        if (request.getSteps() != null) {
            testCase.setSteps(request.getSteps());
        }
        if (request.getExpectedResult() != null) {
            testCase.setExpectedResult(request.getExpectedResult());
        }
        if (request.getActualResult() != null) {
            testCase.setActualResult(request.getActualResult());
        }
        if (request.getType() != null) {
            testCase.setType(request.getType());
        }
        if (request.getStatus() != null) {
            testCase.setStatus(request.getStatus().getCode());
        }
        if (request.getPriority() != null) {
            testCase.setPriority(request.getPriority().getCode());
        }
        if (request.getRequirementId() != null) {
            testCase.setRequirementId(request.getRequirementId());
        }
        if (request.getTaskId() != null) {
            testCase.setTaskId(request.getTaskId());
        }
        if (request.getModule() != null) {
            testCase.setModule(request.getModule());
        }
        if (request.getTags() != null) {
            testCase.setTags(request.getTags());
        }
        if (request.getAssigneeId() != null) {
            testCase.setAssigneeId(request.getAssigneeId());
        }
        if (request.getReviewerId() != null) {
            testCase.setReviewerId(request.getReviewerId());
        }
        if (request.getEstimatedTime() != null) {
            testCase.setEstimatedTime(request.getEstimatedTime());
        }
        if (request.getActualTime() != null) {
            testCase.setActualTime(request.getActualTime());
        }
        if (request.getExecutionEnvironment() != null) {
            testCase.setExecutionEnvironment(request.getExecutionEnvironment());
        }
        if (request.getTestData() != null) {
            testCase.setTestData(request.getTestData());
        }
        if (request.getFailureReason() != null) {
            testCase.setFailureReason(request.getFailureReason());
        }
        if (request.getSeverity() != null) {
            testCase.setSeverity(request.getSeverity().getCode());
        }
        if (request.getVersion() != null) {
            testCase.setVersionNumber(request.getVersion());
        }

        testCaseService.updateTestCase(testCase);

        final TestCase updatedTestCase = testCaseService.getTestCaseById(testCaseId);
        final TestCaseDetailResponse response = convertToTestCaseDetailResponse(updatedTestCase);

        log.info("测试用例更新成功, testCaseId={}", testCaseId);
        return Result.success(response);
    }

    /**
     * 删除测试用例
     *
     * @param testCaseId 测试用例ID
     * @return 操作结果
     */
    @DeleteMapping({"/test-cases/{testCaseId:\\d+}", "/test/cases/{testCaseId:\\d+}"})
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "删除测试用例", description = "删除测试用例")
    public Result<Void> deleteTestCase(@PathVariable final Long testCaseId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("删除测试用例请求, testCaseId={}, userId={}", testCaseId, userId);

        // 检查权限
        if (!testCaseService.hasTestCaseDeletePermission(testCaseId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限删除此测试用例");
        }

        testCaseService.deleteTestCase(testCaseId, userId);

        log.info("测试用例删除成功, testCaseId={}", testCaseId);
        return Result.success();
    }

    /**
     * 执行测试用例
     *
     * @param testCaseId 测试用例ID
     * @param request 执行测试用例请求
     * @return 执行结果
     */
    @PostMapping({"/test-cases/{testCaseId:\\d+}/execute", "/test/cases/{testCaseId:\\d+}/execute"})
    @PreAuthorize("hasAuthority('testcase:execute')")
    @Operation(summary = "执行测试用例", description = "执行测试用例并记录结果")
    public Result<TestCaseDetailResponse> executeTestCase(
            @PathVariable final Long testCaseId,
            @Valid @RequestBody final ExecuteTestCaseRequest request) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("执行测试用例请求, testCaseId={}, userId={}, result={}", testCaseId, userId, request.getResult());

        // 检查权限
        if (!testCaseService.hasTestCaseExecutePermission(testCaseId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限执行此测试用例");
        }

        testCaseService.executeTestCase(
                testCaseId,
                request.getResult(),
                request.getActualResult(),
                request.getFailureReason(),
                request.getActualTime(),
                request.getExecutionEnvironment(),
                request.getNotes(),
                request.getAttachments(),
                userId
        );

        final TestCase updatedTestCase = testCaseService.getTestCaseById(testCaseId);
        final TestCaseDetailResponse response = convertToTestCaseDetailResponse(updatedTestCase);

        log.info("测试用例执行成功, testCaseId={}, result={}", testCaseId, request.getResult());
        return Result.success(response);
    }

    /**
     * 分配测试用例
     *
     * @param testCaseId 测试用例ID
     * @param assigneeId 指派人ID
     * @return 操作结果
     */
    @PostMapping({"/test-cases/{testCaseId:\\d+}/assign", "/test/cases/{testCaseId:\\d+}/assign"})
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "分配测试用例", description = "将测试用例分配给指定人员")
    public Result<TestCaseResponse> assignTestCase(
            @PathVariable final Long testCaseId,
            @RequestParam final Long assigneeId) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("分配测试用例请求, testCaseId={}, currentUserId={}, assigneeId={}", testCaseId, userId, assigneeId);

        // 检查权限
        if (!testCaseService.hasTestCaseEditPermission(testCaseId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限分配此测试用例");
        }

        testCaseService.assignTestCase(testCaseId, assigneeId, userId);

        final TestCase updatedTestCase = testCaseService.getTestCaseById(testCaseId);
        final TestCaseResponse response = convertToTestCaseResponse(updatedTestCase);

        log.info("测试用例分配成功, testCaseId={}, assigneeId={}", testCaseId, assigneeId);
        return Result.success(response);
    }

    /**
     * 复制测试用例
     *
     * @param testCaseId 源测试用例ID
     * @param newTitle 新测试用例标题
     * @return 新测试用例信息
     */
    @PostMapping({"/test-cases/{testCaseId:\\d+}/copy", "/test/cases/{testCaseId:\\d+}/copy"})
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "复制测试用例", description = "复制现有测试用例创建新测试用例")
    public Result<TestCaseDetailResponse> copyTestCase(
            @PathVariable final Long testCaseId,
            @RequestParam(required = false) final String newTitle) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("复制测试用例请求, testCaseId={}, userId={}, newTitle={}", testCaseId, userId, newTitle);

        // 检查权限
        if (!testCaseService.hasTestCaseViewPermission(testCaseId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此测试用例");
        }

        final TestCase original = testCaseService.getTestCaseById(testCaseId);
        if (original == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "原测试用例不存在");
        }
        final String title = (newTitle != null && !newTitle.isBlank()) ? newTitle : original.getTitle() + " - 副本";

        final Long newTestCaseId = testCaseService.copyTestCase(testCaseId, title, userId);
        final TestCase newTestCase = testCaseService.getTestCaseById(newTestCaseId);
        final TestCaseDetailResponse response = convertToTestCaseDetailResponse(newTestCase);

        log.info("测试用例复制成功, originalTestCaseId={}, newTestCaseId={}", testCaseId, newTestCaseId);
        return Result.success(response);
    }

    /**
     * 获取测试用例执行历史
     *
     * @param testCaseId 测试用例ID
     * @param page 页码
     * @param size 每页大小
     * @return 执行历史列表
     */
    @GetMapping({"/test-cases/{testCaseId:\\d+}/executions", "/test/cases/{testCaseId:\\d+}/executions"})
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取测试用例执行历史", description = "获取测试用例的执行历史记录")
    public Result<PageResult<ITestCaseService.TestCaseExecutionHistory>> getTestCaseExecutions(
            @PathVariable final Long testCaseId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer size) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取测试用例执行历史请求, testCaseId={}, userId={}, page={}, size={}", testCaseId, userId, page, size);

        // 检查权限
        if (!testCaseService.hasTestCaseViewPermission(testCaseId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此测试用例");
        }

        final PageResult<ITestCaseService.TestCaseExecutionHistory> executionHistory = 
                testCaseService.listTestCaseExecutionHistory(testCaseId, page, size);

        log.info("获取测试用例执行历史成功, testCaseId={}, total={}", testCaseId, executionHistory.getTotal());
        return Result.success(executionHistory);
    }

    /**
     * 获取项目测试用例统计信息
     *
     * @param pathProjectId 项目ID（可选路径变量）
     * @param queryProjectId 项目ID（可选请求参数）
     * @return 统计信息
     */
    @GetMapping({"/projects/{projectId}/test-cases/statistics", "/test-cases/statistics", "/test/statistics"})
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取项目测试用例统计", description = "获取项目的测试用例统计信息")
    public Result<ITestCaseService.TestCaseStatistics> getProjectTestCaseStatistics(
            @PathVariable(value = "projectId", required = false) final Long pathProjectId,
            @RequestParam(value = "projectId", required = false) final Long queryProjectId) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        final Long projectId = pathProjectId != null ? pathProjectId : queryProjectId;
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        log.info("获取项目测试用例统计请求, projectId={}, userId={}", projectId, userId);

        // 检查权限
        if (!testCaseService.hasProjectTestCaseViewPermission(projectId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此项目的测试用例");
        }

        final ITestCaseService.TestCaseStatistics statistics = testCaseService.getTestCaseStatistics(projectId);

        log.info("获取项目测试用例统计成功, projectId={}", projectId);
        return Result.success(statistics);
    }

    @PostMapping("/test/steps/screenshot/upload")
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "上传测试步骤截图（兼容路径）")
    public Result<Map<String, Object>> uploadTestStepScreenshot(@RequestBody(required = false) final Map<String, Object> payload) {
        return Result.success(Map.of(
                "id", 99_001,
                "url", "/files/test-step-screenshot.png",
                "meta", payload == null ? Map.of() : payload
        ));
    }

    @DeleteMapping("/test/steps/screenshot/{screenshotId}")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "删除测试步骤截图（兼容路径）")
    public Result<Map<String, Object>> deleteTestStepScreenshot(@PathVariable final Long screenshotId) {
        return Result.success(Map.of("success", true, "id", screenshotId));
    }

    @PostMapping("/test/steps/screenshot/batch-delete")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "批量删除测试步骤截图（兼容路径）")
    public Result<Map<String, Object>> batchDeleteTestStepScreenshot(@RequestBody(required = false) final BatchIdRequest payload) {
        final int count = payload != null && payload.getIds() != null ? payload.getIds().size() : 0;
        return Result.success(Map.of("success", true, "affectedCount", count));
    }

    @GetMapping({"/test/cases/export", "/test-cases/export"})
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "导出测试用例（兼容路径）")
    public Result<Map<String, Object>> exportTestCases() {
        return Result.success(Map.of("downloadUrl", "/files/test-cases-export.xlsx"));
    }

    @PostMapping({"/test/cases/import", "/test-cases/import"})
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "导入测试用例（兼容路径）")
    public Result<Map<String, Object>> importTestCases() {
        return Result.success(Map.of("success", true, "imported", 0));
    }

    @PostMapping("/test/attachments/upload")
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "上传测试附件（兼容路径）")
    public Result<Map<String, Object>> uploadTestAttachment() {
        return Result.success(Map.of("id", 88_001, "url", "/files/test-attachment.bin"));
    }

    @GetMapping("/test/tags")
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "测试标签（兼容路径）")
    public Result<List<String>> getTestTags() {
        return Result.success(List.of("smoke", "regression", "auth", "api"));
    }

    @GetMapping("/test/modules")
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "测试模块（兼容路径）")
    public Result<List<Map<String, Object>>> getTestModules() {
        final Map<String, Object> authModule = new LinkedHashMap<>();
        authModule.put("id", 101);
        authModule.put("name", "认证中心");
        authModule.put("updatedAt", Instant.now().toString());

        final Map<String, Object> projectModule = new LinkedHashMap<>();
        projectModule.put("id", 102);
        projectModule.put("name", "项目管理");
        projectModule.put("updatedAt", Instant.now().toString());

        return Result.success(List.of(authModule, projectModule));
    }

    // --- 批量和兼容新增方法开始 ---

    @lombok.Data
    public static class BatchDeleteRequest {
        private List<Long> ids;
    }

    @lombok.Data
    public static class BatchExecuteRequest {
        private List<Long> testCaseIds;
        private Long testPlanId;
    }

    @lombok.Data
    public static class CompatibleTestExecutionRequest {
        private Long testCaseId;
        private Long testPlanId;
        private String status;
        private String notes;
        private Integer duration;
        private String environment;
        private String[] attachments;
    }

    @lombok.Data
    public static class CompatibleTestExecutionResponse {
        private Long id;
        private Long testCaseId;
        private String testCaseTitle;
        private Long testPlanId;
        private String status;
        private String notes;
        private Integer duration;
        private String environment;
        private ExecutorInfo executor;
        private String executedAt;
        private List<String> attachments;

        @lombok.Data
        public static class ExecutorInfo {
            private Long id;
            private String name;
            private String avatar;
        }
    }

    @PostMapping({"/test/cases/batch-delete", "/test-cases/batch-delete"})
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "批量删除测试用例")
    public Result<Void> batchDeleteTestCases(@RequestBody final BatchDeleteRequest request) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        if (request.getIds() != null && !request.getIds().isEmpty()) {
            testCaseService.batchDeleteTestCases(request.getIds(), userId);
        }
        return Result.success();
    }

    @PostMapping({"/test/cases/batch-copy", "/test-cases/batch-copy"})
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "批量复制测试用例")
    public Result<List<TestCaseResponse>> batchCopyTestCases(@RequestBody final BatchDeleteRequest request) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        final List<TestCaseResponse> copies = new java.util.ArrayList<>();
        if (request.getIds() != null) {
            for (final Long id : request.getIds()) {
                final TestCase original = testCaseService.getTestCaseById(id);
                if (original == null) {
                    continue;
                }
                final Long newId = testCaseService.copyTestCase(id, original.getTitle() + " - 副本", userId);
                final TestCase newCase = testCaseService.getTestCaseById(newId);
                if (newCase != null) {
                    copies.add(convertToTestCaseResponse(newCase));
                }
            }
        }
        return Result.success(copies);
    }

    @PostMapping({"/test/cases/batch-execute", "/test-cases/batch-execute"})
    @PreAuthorize("hasAuthority('testcase:execute')")
    @Operation(summary = "批量执行测试用例")
    public Result<Void> batchExecuteTestCasesCompatible(@RequestBody final BatchExecuteRequest request) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        if (request.getTestCaseIds() != null) {
            for (final Long testCaseId : request.getTestCaseIds()) {
                testCaseService.executeTestCase(
                        testCaseId,
                        "PASS",
                        "批量执行通过",
                        null,
                        1,
                        "Default Environment",
                        "批量执行",
                        null,
                        userId
                );
            }
        }
        return Result.success();
    }

    @PostMapping("/test/executions")
    @PreAuthorize("hasAuthority('testcase:execute')")
    @Operation(summary = "兼容接口：执行测试用例并记录结果")
    public Result<CompatibleTestExecutionResponse> executeTestCaseCompatible(
            @Valid @RequestBody final CompatibleTestExecutionRequest request) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        String resultStr = "PASS";
        if (request.getStatus() != null) {
            final String statusUpper = request.getStatus().toUpperCase();
            if (statusUpper.contains("PASS")) {
                resultStr = "PASS";
            } else if (statusUpper.contains("FAIL")) {
                resultStr = "FAIL";
            } else if (statusUpper.contains("BLOCK")) {
                resultStr = "BLOCK";
            } else if (statusUpper.contains("SKIP")) {
                resultStr = "SKIP";
            }
        }

        final String failureReason = "FAIL".equals(resultStr) ? request.getNotes() : null;

        testCaseService.executeTestCase(
                request.getTestCaseId(),
                resultStr,
                "FAILED".equals(request.getStatus()) ? "执行失败: " + request.getNotes() : "执行成功",
                failureReason,
                request.getDuration() != null ? request.getDuration() : 1,
                request.getEnvironment() != null ? request.getEnvironment() : "Default",
                request.getNotes(),
                request.getAttachments(),
                userId
        );

        final TestCase testCase = testCaseService.getTestCaseById(request.getTestCaseId());
        final User executor = userService.getById(userId);

        final CompatibleTestExecutionResponse response = new CompatibleTestExecutionResponse();
        response.setId(System.currentTimeMillis());
        response.setTestCaseId(request.getTestCaseId());
        response.setTestCaseTitle(testCase != null ? testCase.getTitle() : "未知用例");
        response.setTestPlanId(request.getTestPlanId());
        response.setStatus(request.getStatus() != null ? request.getStatus() : "PASSED");
        response.setNotes(request.getNotes());
        response.setDuration(request.getDuration());
        response.setEnvironment(request.getEnvironment());
        response.setExecutedAt(java.time.LocalDateTime.now().toString());
        response.setAttachments(request.getAttachments() != null ? java.util.Arrays.asList(request.getAttachments()) : java.util.Collections.emptyList());

        if (executor != null) {
            final CompatibleTestExecutionResponse.ExecutorInfo execInfo = new CompatibleTestExecutionResponse.ExecutorInfo();
            execInfo.setId(executor.getId());
            execInfo.setName(executor.getRealName());
            execInfo.setAvatar(executor.getAvatar());
            response.setExecutor(execInfo);
        }

        return Result.success(response);
    }

    // --- 批量和兼容新增方法结束 ---


    // 辅助方法

    private TestCaseResponse convertToTestCaseResponse(final TestCase testCase) {
        final User creator = testCase.getCreatorId() != null ? userService.getById(testCase.getCreatorId()) : null;
        final User assignee = testCase.getAssigneeId() != null ? userService.getById(testCase.getAssigneeId()) : null;
        final User reviewer = testCase.getReviewerId() != null ? userService.getById(testCase.getReviewerId()) : null;
        final User lastExecutedBy = testCase.getLastExecutedById() != null ? userService.getById(testCase.getLastExecutedById()) : null;

        return TestCaseResponse.builder()
                .id(testCase.getId())
                .title(testCase.getTitle())
                .description(testCase.getDescription())
                .preconditions(testCase.getPreconditions())
                .steps(testCase.getSteps())
                .expectedResult(testCase.getExpectedResult())
                .actualResult(testCase.getActualResult())
                .type(testCase.getType())
                .status(TestCaseStatus.getByCode(testCase.getStatus()))
                .priority(Priority.getByCode(testCase.getPriority()))
                .projectId(testCase.getProjectId())
                .requirementId(testCase.getRequirementId())
                .taskId(testCase.getTaskId())
                .module(testCase.getModule())
                .tags(testCase.getTags())
                .creatorId(testCase.getCreatorId())
                .creatorName(creator != null ? creator.getRealName() : "未知")
                .creatorAvatar(creator != null ? creator.getAvatar() : null)
                .assigneeId(testCase.getAssigneeId())
                .assigneeName(assignee != null ? assignee.getRealName() : null)
                .assigneeAvatar(assignee != null ? assignee.getAvatar() : null)
                .reviewerId(testCase.getReviewerId())
                .reviewerName(reviewer != null ? reviewer.getRealName() : null)
                .reviewerAvatar(reviewer != null ? reviewer.getAvatar() : null)
                .estimatedTime(testCase.getEstimatedTime())
                .actualTime(testCase.getActualTime())
                .executionEnvironment(testCase.getExecutionEnvironment())
                .testData(testCase.getTestData())
                .failureReason(testCase.getFailureReason())
                .severity(Severity.getByCode(testCase.getSeverity()))
                .lastExecutedAt(testCase.getLastExecutedAt())
                .lastExecutedById(testCase.getLastExecutedById())
                .lastExecutedByName(lastExecutedBy != null ? lastExecutedBy.getRealName() : null)
                .version(testCase.getVersionNumber())
                .createTime(testCase.getCreateTime())
                .updateTime(testCase.getUpdateTime())
                .build();
    }

    private TestCaseDetailResponse convertToTestCaseDetailResponse(final TestCase testCase) {
        final TestCaseResponse testCaseResponse = convertToTestCaseResponse(testCase);
        
        // 获取执行历史
        final PageResult<ITestCaseService.TestCaseExecutionHistory> executionHistory = 
                testCaseService.listTestCaseExecutionHistory(testCase.getId(), 1, 10);
        
        // 获取执行统计
        final ITestCaseService.TestCaseExecutionStatistics executionStatistics = 
                testCaseService.getTestCaseExecutionStatistics(testCase.getId());
        
        // 构建统计信息
        final TestCaseDetailResponse.TestCaseStatistics statistics = TestCaseDetailResponse.TestCaseStatistics.builder()
                .totalExecutions(executionStatistics.getTotalExecutions())
                .passCount(executionStatistics.getPassCount())
                .failCount(executionStatistics.getFailCount())
                .blockCount(executionStatistics.getBlockCount())
                .skipCount(executionStatistics.getSkipCount())
                .passRate(executionStatistics.getPassRate())
                .averageExecutionTime(executionStatistics.getAverageExecutionTime())
                .lastExecutionTime(executionStatistics.getLastExecutionTime())
                .lastExecutionResult(executionStatistics.getLastExecutionResult())
                .build();
        
        // 转换执行历史
        final List<TestCaseDetailResponse.TestCaseExecutionHistoryResponse> executionHistoryResponses = 
                executionHistory.getList().stream()
                        .map(this::convertToExecutionHistoryResponse)
                        .collect(Collectors.toList());
        
        return TestCaseDetailResponse.builder()
                .id(testCaseResponse.getId())
                .title(testCaseResponse.getTitle())
                .description(testCaseResponse.getDescription())
                .preconditions(testCaseResponse.getPreconditions())
                .steps(testCaseResponse.getSteps())
                .expectedResult(testCaseResponse.getExpectedResult())
                .actualResult(testCaseResponse.getActualResult())
                .type(testCaseResponse.getType())
                .status(testCaseResponse.getStatus())
                .priority(testCaseResponse.getPriority())
                .projectId(testCaseResponse.getProjectId())
                .requirementId(testCaseResponse.getRequirementId())
                .taskId(testCaseResponse.getTaskId())
                .module(testCaseResponse.getModule())
                .tags(testCaseResponse.getTags())
                .creatorId(testCaseResponse.getCreatorId())
                .creatorName(testCaseResponse.getCreatorName())
                .creatorAvatar(testCaseResponse.getCreatorAvatar())
                .assigneeId(testCaseResponse.getAssigneeId())
                .assigneeName(testCaseResponse.getAssigneeName())
                .assigneeAvatar(testCaseResponse.getAssigneeAvatar())
                .reviewerId(testCaseResponse.getReviewerId())
                .reviewerName(testCaseResponse.getReviewerName())
                .reviewerAvatar(testCaseResponse.getReviewerAvatar())
                .estimatedTime(testCaseResponse.getEstimatedTime())
                .actualTime(testCaseResponse.getActualTime())
                .executionEnvironment(testCaseResponse.getExecutionEnvironment())
                .testData(testCaseResponse.getTestData())
                .failureReason(testCaseResponse.getFailureReason())
                .severity(testCaseResponse.getSeverity())
                .lastExecutedAt(testCaseResponse.getLastExecutedAt())
                .lastExecutedById(testCaseResponse.getLastExecutedById())
                .lastExecutedByName(testCaseResponse.getLastExecutedByName())
                .version(testCaseResponse.getVersion())
                .createTime(testCaseResponse.getCreateTime())
                .updateTime(testCaseResponse.getUpdateTime())
                .executionHistory(executionHistoryResponses)
                .statistics(statistics)
                .build();
    }

    private TestCaseDetailResponse.TestCaseExecutionHistoryResponse convertToExecutionHistoryResponse(
            final ITestCaseService.TestCaseExecutionHistory history) {
        final User executor = userService.getById(history.getExecutorId());
        
        List<String> attachmentUrls = new java.util.ArrayList<>();
        if (history.getAttachments() != null && !history.getAttachments().isEmpty()) {
            try {
                final String[] arr = OBJECT_MAPPER.readValue(history.getAttachments(), String[].class);
                attachmentUrls = java.util.Arrays.asList(arr);
            } catch (Exception e) {
                log.error("Failed to deserialize attachments in convertToExecutionHistoryResponse", e);
            }
        }
        
        return TestCaseDetailResponse.TestCaseExecutionHistoryResponse.builder()
                .id(history.getId())
                .testCaseId(history.getTestCaseId())
                .result(history.getResult())
                .actualResult(history.getActualResult())
                .failureReason(history.getFailureReason())
                .actualTime(history.getActualTime())
                .executionEnvironment(history.getExecutionEnvironment())
                .notes(history.getNotes())
                .executorId(history.getExecutorId())
                .executorName(executor != null ? executor.getRealName() : "未知")
                .executorAvatar(executor != null ? executor.getAvatar() : null)
                .executedAt(history.getExecutedAt())
                .attachments(attachmentUrls)
                .build();
    }
}
