package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectService;
import com.promanage.service.ITestPlanService;
import com.promanage.service.IUserService;
import com.promanage.service.entity.TestPlan;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 测试计划管理（M1-07：已接真实持久化，去除内存 mock）。
 * <p>
 * 保留 {@link TestPlanCompat} DTO 契约以兼容前端（String 状态/日期字符串），
 * 内部 entity 用 int 状态 + LocalDate，由 toCompat 做转换。
 * </p>
 * <p>
 * M2-03c：补充 ABAC（项目成员校验）。每个端点在执行前通过
 * {@link IProjectService#isMember(Long, Long)} 校验当前用户是否为计划所属项目的成员，
 * 越权访问抛 {@link BusinessException}({@link ResultCode#NOT_PROJECT_MEMBER})（HTTP 403）。
 * 同时修复租户隔离缺陷：organizationId 不再硬编码 1L，改由当前用户解析；
 * 创建计划时 projectId 为必填，不再默认 1L。
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/test/plans")
@RequiredArgsConstructor
@Tag(name = "测试计划管理", description = "测试计划 CRUD 接口")
public class TestPlanController {

    private final ITestPlanService testPlanService;  // SP-7 阶段2: 改走 Service(承重墙§2.2)
    private final IProjectService projectService;
    private final IUserService userService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    /** 状态码映射：String(前端契约) ↔ Integer(entity) */
    private static final Map<String, Integer> STATUS_TO_CODE = Map.of(
            "planning", 0, "in_progress", 1, "completed", 2, "cancelled", 3);
    private static final Map<Integer, String> CODE_TO_STATUS = Map.of(
            0, "planning", 1, "in_progress", 2, "completed", 3, "cancelled");

    @Data
    public static class TestPlanCompat {
        private Long id;
        private String name;
        private String description;
        private Long projectId;
        private String projectName;
        private String startDate;
        private String endDate;
        private String status;
        private List<Long> testCaseIds;
        private Integer testCaseCount;
        private Integer passedCount;
        private Integer failedCount;
        private Integer blockedCount;
        private Integer skippedCount;
        private Integer progress;
        private UserInfo owner;
        private List<UserInfo> members;
        private String createdAt;
        private String updatedAt;

        @Data
        public static class UserInfo {
            private Long id;
            private String name;
            private String avatar;
        }
    }

    @GetMapping
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取测试计划列表")
    public Result<List<TestPlanCompat>> getTestPlans(@RequestParam final Long projectId) {
        log.info("获取项目 {} 的测试计划列表", projectId);
        assertProjectMember(projectId, currentUserId());
        final List<TestPlan> plans = testPlanService.listByProjectId(projectId);
        return Result.success(plans.stream().map(this::toCompat).collect(Collectors.toList()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:view')")
    @Operation(summary = "获取测试计划详情")
    public Result<TestPlanCompat> getTestPlan(@PathVariable final Long id) {
        log.info("获取测试计划详情, id={}", id);
        final TestPlan plan = testPlanService.getById(id);
        if (plan == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "测试计划不存在");
        }
        assertProjectMember(plan.getProjectId(), currentUserId());
        return Result.success(toCompat(plan));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "创建测试计划")
    public Result<TestPlanCompat> createTestPlan(@RequestBody final TestPlanCompat request) {
        log.info("创建测试计划: {}", request.getName());
        final Long currentUserId = currentUserId();
        final Long projectId = request.getProjectId();
        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        assertProjectMember(projectId, currentUserId);

        final TestPlan plan = new TestPlan();
        plan.setName(request.getName());
        plan.setDescription(request.getDescription());
        plan.setProjectId(projectId);
        plan.setStartDate(parseDate(request.getStartDate()));
        plan.setEndDate(parseDate(request.getEndDate()));
        plan.setStatus(toStatusCode(request.getStatus() != null ? request.getStatus() : "planning"));
        plan.setOwnerId(currentUserId);
        plan.setTestCaseIds(toTestCaseIdsJson(request.getTestCaseIds()));
        plan.setOrganizationId(currentOrgId(currentUserId));

        testPlanService.save(plan);
        return Result.success(toCompat(plan));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更新测试计划")
    public Result<TestPlanCompat> updateTestPlan(@PathVariable final Long id, @RequestBody final TestPlanCompat request) {
        log.info("更新测试计划, id={}", id);
        final TestPlan plan = testPlanService.getById(id);
        if (plan == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "测试计划不存在");
        }
        assertProjectMember(plan.getProjectId(), currentUserId());

        if (request.getName() != null) {
            plan.setName(request.getName());
        }
        if (request.getDescription() != null) {
            plan.setDescription(request.getDescription());
        }
        if (request.getStartDate() != null) {
            plan.setStartDate(parseDate(request.getStartDate()));
        }
        if (request.getEndDate() != null) {
            plan.setEndDate(parseDate(request.getEndDate()));
        }
        if (request.getStatus() != null) {
            plan.setStatus(toStatusCode(request.getStatus()));
        }
        if (request.getTestCaseIds() != null) {
            plan.setTestCaseIds(toTestCaseIdsJson(request.getTestCaseIds()));
        }

        testPlanService.updateById(plan);
        return Result.success(toCompat(plan));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "删除测试计划")
    public Result<Void> deleteTestPlan(@PathVariable final Long id) {
        log.info("删除测试计划, id={}", id);
        final TestPlan plan = testPlanService.getById(id);
        if (plan == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "测试计划不存在");
        }
        assertProjectMember(plan.getProjectId(), currentUserId());
        testPlanService.removeById(id);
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
    private Long currentOrgId(final Long userId) {
        final User user = userService.getById(userId);
        return (user != null && user.getOrganizationId() != null) ? user.getOrganizationId() : 1L;
    }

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

    private TestPlanCompat toCompat(final TestPlan plan) {
        final TestPlanCompat dto = new TestPlanCompat();
        dto.setId(plan.getId());
        dto.setName(plan.getName());
        dto.setDescription(plan.getDescription());
        dto.setProjectId(plan.getProjectId());
        dto.setStartDate(plan.getStartDate() != null ? plan.getStartDate().format(DATE_FMT) : null);
        dto.setEndDate(plan.getEndDate() != null ? plan.getEndDate().format(DATE_FMT) : null);
        dto.setStatus(CODE_TO_STATUS.getOrDefault(plan.getStatus(), "planning"));
        final List<Long> tcIds = parseTestCaseIds(plan.getTestCaseIds());
        dto.setTestCaseIds(tcIds);
        dto.setTestCaseCount(tcIds.size());
        dto.setPassedCount(0);
        dto.setFailedCount(0);
        dto.setBlockedCount(0);
        dto.setSkippedCount(0);
        dto.setProgress(0);
        dto.setCreatedAt(plan.getCreateTime() != null ? plan.getCreateTime().toString() : null);
        dto.setUpdatedAt(plan.getUpdateTime() != null ? plan.getUpdateTime().toString() : null);
        return dto;
    }

    private Integer toStatusCode(final String status) {
        return STATUS_TO_CODE.getOrDefault(status != null ? status : "planning", 0);
    }

    private LocalDate parseDate(final String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(dateStr.length() >= 10 ? dateStr.substring(0, 10) : dateStr, DATE_FMT);
        } catch (Exception e) {
            return null;
        }
    }

    /** 用例 ID 集合 ↔ JSON text（简单逗号分隔，避免引入 jsonb） */
    private String toTestCaseIdsJson(final List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private List<Long> parseTestCaseIds(final String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(json.split(","))
                .filter(s -> !s.isBlank())
                .map(Long::valueOf)
                .collect(Collectors.toList());
    }
}
