package com.promanage.api.controller;

import com.promanage.common.domain.Result;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/test/plans")
@Tag(name = "测试计划管理", description = "测试计划CRUD接口(内存态兼容端点)")
public class TestPlanController {

    @Data
    public static class TestPlanCompat {
        private Long id;
        private String name;
        private String description;
        private Long projectId;
        private String projectName;
        private String startDate;
        private String endDate;
        private String status; // 'planning' | 'in_progress' | 'completed' | 'cancelled'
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

    private static final Map<Long, TestPlanCompat> PLANS = new ConcurrentHashMap<>();
    private static final AtomicLong ID_GENERATOR = new AtomicLong(100);

    static {
        // Pre-populate a mock test plan
        TestPlanCompat plan = new TestPlanCompat();
        plan.setId(1L);
        plan.setName("系统集成测试计划");
        plan.setDescription("验证系统前后端主流程联调、权限校验、搜索高亮及组织管理逻辑的完整性。");
        plan.setProjectId(1L);
        plan.setProjectName("ProManage 核心系统");
        plan.setStartDate("2026-05-01");
        plan.setEndDate("2026-06-01");
        plan.setStatus("in_progress");
        
        List<Long> tcIds = new ArrayList<>();
        tcIds.add(1L);
        tcIds.add(2L);
        tcIds.add(3L);
        plan.setTestCaseIds(tcIds);
        plan.setTestCaseCount(tcIds.size());
        plan.setPassedCount(2);
        plan.setFailedCount(1);
        plan.setBlockedCount(0);
        plan.setSkippedCount(0);
        plan.setProgress(66);
        
        TestPlanCompat.UserInfo owner = new TestPlanCompat.UserInfo();
        owner.setId(1L);
        owner.setName("管理员");
        plan.setOwner(owner);

        List<TestPlanCompat.UserInfo> members = new ArrayList<>();
        members.add(owner);
        plan.setMembers(members);

        plan.setCreatedAt("2026-05-26T00:00:00");
        plan.setUpdatedAt("2026-05-26T00:00:00");

        PLANS.put(plan.getId(), plan);
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('testcase:list','test:view')")
    @Operation(summary = "获取测试计划列表")
    public Result<List<TestPlanCompat>> getTestPlans(@RequestParam Long projectId) {
        log.info("获取项目 {} 的测试计划列表", projectId);
        List<TestPlanCompat> result = PLANS.values().stream()
                .filter(p -> p.getProjectId().equals(projectId))
                .collect(Collectors.toList());
        return Result.success(result);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('testcase:list','test:view')")
    @Operation(summary = "获取测试计划详情")
    public Result<TestPlanCompat> getTestPlan(@PathVariable Long id) {
        log.info("获取测试计划详情, id={}", id);
        TestPlanCompat plan = PLANS.get(id);
        if (plan == null) {
            throw new BusinessException("测试计划不存在");
        }
        return Result.success(plan);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('testcase:create')")
    @Operation(summary = "创建测试计划")
    public Result<TestPlanCompat> createTestPlan(@RequestBody TestPlanCompat request) {
        log.info("创建测试计划: {}", request.getName());
        Long currentUserId = SecurityUtils.getCurrentUserId().orElse(1L);

        TestPlanCompat plan = new TestPlanCompat();
        plan.setId(ID_GENERATOR.getAndIncrement());
        plan.setName(request.getName());
        plan.setDescription(request.getDescription());
        plan.setProjectId(request.getProjectId() != null ? request.getProjectId() : 1L);
        plan.setProjectName(request.getProjectName() != null ? request.getProjectName() : "ProManage 核心系统");
        plan.setStartDate(request.getStartDate() != null ? request.getStartDate() : "2026-05-26");
        plan.setEndDate(request.getEndDate() != null ? request.getEndDate() : "2026-06-26");
        plan.setStatus(request.getStatus() != null ? request.getStatus() : "planning");
        
        List<Long> tcIds = request.getTestCaseIds() != null ? request.getTestCaseIds() : new ArrayList<>();
        plan.setTestCaseIds(tcIds);
        plan.setTestCaseCount(tcIds.size());
        plan.setPassedCount(0);
        plan.setFailedCount(0);
        plan.setBlockedCount(0);
        plan.setSkippedCount(0);
        plan.setProgress(0);

        TestPlanCompat.UserInfo owner = new TestPlanCompat.UserInfo();
        owner.setId(currentUserId);
        owner.setName("当前用户");
        plan.setOwner(owner);

        List<TestPlanCompat.UserInfo> members = new ArrayList<>();
        members.add(owner);
        plan.setMembers(members);

        plan.setCreatedAt(LocalDateTime.now().toString());
        plan.setUpdatedAt(LocalDateTime.now().toString());

        PLANS.put(plan.getId(), plan);
        return Result.success(plan);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:update')")
    @Operation(summary = "更新测试计划")
    public Result<TestPlanCompat> updateTestPlan(@PathVariable Long id, @RequestBody TestPlanCompat request) {
        log.info("更新测试计划, id={}", id);
        TestPlanCompat plan = PLANS.get(id);
        if (plan == null) {
            throw new BusinessException("测试计划不存在");
        }

        if (request.getName() != null) plan.setName(request.getName());
        if (request.getDescription() != null) plan.setDescription(request.getDescription());
        if (request.getStartDate() != null) plan.setStartDate(request.getStartDate());
        if (request.getEndDate() != null) plan.setEndDate(request.getEndDate());
        if (request.getStatus() != null) plan.setStatus(request.getStatus());
        if (request.getTestCaseIds() != null) {
            plan.setTestCaseIds(request.getTestCaseIds());
            plan.setTestCaseCount(request.getTestCaseIds().size());
        }

        plan.setUpdatedAt(LocalDateTime.now().toString());
        return Result.success(plan);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('testcase:delete')")
    @Operation(summary = "删除测试计划")
    public Result<Void> deleteTestPlan(@PathVariable Long id) {
        log.info("删除测试计划, id={}", id);
        PLANS.remove(id);
        return Result.success();
    }
}
