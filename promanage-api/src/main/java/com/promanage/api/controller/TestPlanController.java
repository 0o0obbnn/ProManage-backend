package com.promanage.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.Result;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.TestPlan;
import com.promanage.service.mapper.TestPlanMapper;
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
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/test/plans")
@RequiredArgsConstructor
@Tag(name = "测试计划管理", description = "测试计划 CRUD 接口")
public class TestPlanController {

    private final TestPlanMapper testPlanMapper;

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
    @PreAuthorize("hasAnyAuthority('testcase:list','test:view')")
    @Operation(summary = "获取测试计划列表")
    public Result<List<TestPlanCompat>> getTestPlans(@RequestParam Long projectId) {
        log.info("获取项目 {} 的测试计划列表", projectId);
        List<TestPlan> plans = testPlanMapper.selectList(
                new LambdaQueryWrapper<TestPlan>().eq(TestPlan::getProjectId, projectId));
        return Result.success(plans.stream().map(this::toCompat).collect(Collectors.toList()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('testcase:list','test:view')")
    @Operation(summary = "获取测试计划详情")
    public Result<TestPlanCompat> getTestPlan(@PathVariable Long id) {
        log.info("获取测试计划详情, id={}", id);
        TestPlan plan = testPlanMapper.selectById(id);
        if (plan == null) {
            throw new BusinessException("测试计划不存在");
        }
        return Result.success(toCompat(plan));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "创建测试计划")
    public Result<TestPlanCompat> createTestPlan(@RequestBody TestPlanCompat request) {
        log.info("创建测试计划: {}", request.getName());
        Long currentUserId = SecurityUtils.getCurrentUserId().orElse(1L);

        TestPlan plan = new TestPlan();
        plan.setName(request.getName());
        plan.setDescription(request.getDescription());
        plan.setProjectId(request.getProjectId() != null ? request.getProjectId() : 1L);
        plan.setStartDate(parseDate(request.getStartDate()));
        plan.setEndDate(parseDate(request.getEndDate()));
        plan.setStatus(toStatusCode(request.getStatus() != null ? request.getStatus() : "planning"));
        plan.setOwnerId(currentUserId);
        plan.setTestCaseIds(toTestCaseIdsJson(request.getTestCaseIds()));
        plan.setOrganizationId(1L);

        testPlanMapper.insert(plan);
        return Result.success(toCompat(plan));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更新测试计划")
    public Result<TestPlanCompat> updateTestPlan(@PathVariable Long id, @RequestBody TestPlanCompat request) {
        log.info("更新测试计划, id={}", id);
        TestPlan plan = testPlanMapper.selectById(id);
        if (plan == null) {
            throw new BusinessException("测试计划不存在");
        }

        if (request.getName() != null) plan.setName(request.getName());
        if (request.getDescription() != null) plan.setDescription(request.getDescription());
        if (request.getStartDate() != null) plan.setStartDate(parseDate(request.getStartDate()));
        if (request.getEndDate() != null) plan.setEndDate(parseDate(request.getEndDate()));
        if (request.getStatus() != null) plan.setStatus(toStatusCode(request.getStatus()));
        if (request.getTestCaseIds() != null) plan.setTestCaseIds(toTestCaseIdsJson(request.getTestCaseIds()));

        testPlanMapper.updateById(plan);
        return Result.success(toCompat(plan));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "删除测试计划")
    public Result<Void> deleteTestPlan(@PathVariable Long id) {
        log.info("删除测试计划, id={}", id);
        testPlanMapper.deleteById(id);
        return Result.success();
    }

    // ===== 转换辅助 =====

    private TestPlanCompat toCompat(TestPlan plan) {
        TestPlanCompat dto = new TestPlanCompat();
        dto.setId(plan.getId());
        dto.setName(plan.getName());
        dto.setDescription(plan.getDescription());
        dto.setProjectId(plan.getProjectId());
        dto.setStartDate(plan.getStartDate() != null ? plan.getStartDate().format(DATE_FMT) : null);
        dto.setEndDate(plan.getEndDate() != null ? plan.getEndDate().format(DATE_FMT) : null);
        dto.setStatus(CODE_TO_STATUS.getOrDefault(plan.getStatus(), "planning"));
        List<Long> tcIds = parseTestCaseIds(plan.getTestCaseIds());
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

    private Integer toStatusCode(String status) {
        return STATUS_TO_CODE.getOrDefault(status != null ? status : "planning", 0);
    }

    private LocalDate parseDate(String dateStr) {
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
    private String toTestCaseIdsJson(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private List<Long> parseTestCaseIds(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(json.split(","))
                .filter(s -> !s.isBlank())
                .map(Long::valueOf)
                .collect(Collectors.toList());
    }
}
