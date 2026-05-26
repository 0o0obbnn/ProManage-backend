package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.exception.BusinessException;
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

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/policies")
@Tag(name = "安全策略管理", description = "安全策略管理接口(内存态兼容端点)")
public class PolicyController {

    @Data
    public static class PolicyItemCompat {
        private Long id;
        private String name;
        private String scope;
        private String riskLevel; // LOW, MEDIUM, HIGH, CRITICAL
        private Boolean enabled;
        private String updatedAt;
    }

    @Data
    public static class StatusUpdateRequest {
        private Boolean enabled;
    }

    private static final Map<Long, PolicyItemCompat> POLICIES = new ConcurrentHashMap<>();
    private static final AtomicLong ID_GEN = new AtomicLong(100);

    static {
        // Pre-populate some mock policies
        PolicyItemCompat p1 = new PolicyItemCompat();
        p1.setId(1L);
        p1.setName("密码复杂度策略");
        p1.setScope("GLOBAL");
        p1.setRiskLevel("MEDIUM");
        p1.setEnabled(true);
        p1.setUpdatedAt("2026-05-26T00:00:00");
        POLICIES.put(p1.getId(), p1);

        PolicyItemCompat p2 = new PolicyItemCompat();
        p2.setId(2L);
        p2.setName("多设备登录限制");
        p2.setScope("USER_SESSION");
        p2.setRiskLevel("HIGH");
        p2.setEnabled(false);
        p2.setUpdatedAt("2026-05-26T00:00:00");
        POLICIES.put(p2.getId(), p2);

        PolicyItemCompat p3 = new PolicyItemCompat();
        p3.setId(3L);
        p3.setName("敏感数据导出审批");
        p3.setScope("DOCUMENT");
        p3.setRiskLevel("CRITICAL");
        p3.setEnabled(true);
        p3.setUpdatedAt("2026-05-26T00:00:00");
        POLICIES.put(p3.getId(), p3);
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ORGANIZATION_VIEW','org:view')")
    @Operation(summary = "获取策略列表")
    public Result<List<PolicyItemCompat>> getPolicies() {
        log.info("获取安全策略列表");
        return Result.success(new ArrayList<>(POLICIES.values()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ORGANIZATION_UPDATE')")
    @Operation(summary = "创建安全策略")
    public Result<PolicyItemCompat> createPolicy(@RequestBody PolicyItemCompat request) {
        log.info("创建安全策略: {}", request.getName());
        PolicyItemCompat p = new PolicyItemCompat();
        p.setId(ID_GEN.getAndIncrement());
        p.setName(request.getName());
        p.setScope(request.getScope() != null ? request.getScope() : "GLOBAL");
        p.setRiskLevel(request.getRiskLevel() != null ? request.getRiskLevel() : "LOW");
        p.setEnabled(true);
        p.setUpdatedAt(LocalDateTime.now().toString());

        POLICIES.put(p.getId(), p);
        return Result.success(p);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ORGANIZATION_UPDATE')")
    @Operation(summary = "更新安全策略")
    public Result<PolicyItemCompat> updatePolicy(@PathVariable Long id, @RequestBody PolicyItemCompat request) {
        log.info("更新安全策略, id={}", id);
        PolicyItemCompat p = POLICIES.get(id);
        if (p == null) {
            throw new BusinessException("安全策略不存在");
        }

        if (request.getName() != null) p.setName(request.getName());
        if (request.getScope() != null) p.setScope(request.getScope());
        if (request.getRiskLevel() != null) p.setRiskLevel(request.getRiskLevel());
        p.setUpdatedAt(LocalDateTime.now().toString());

        POLICIES.put(id, p);
        return Result.success(p);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('ORGANIZATION_UPDATE')")
    @Operation(summary = "更改安全策略状态")
    public Result<java.util.Map<String, Boolean>> updatePolicyStatus(@PathVariable Long id, @RequestBody StatusUpdateRequest request) {
        log.info("更改安全策略状态, id={}, enabled={}", id, request.getEnabled());
        PolicyItemCompat p = POLICIES.get(id);
        if (p == null) {
            throw new BusinessException("安全策略不存在");
        }

        p.setEnabled(request.getEnabled());
        p.setUpdatedAt(LocalDateTime.now().toString());
        POLICIES.put(id, p);

        java.util.Map<String, Boolean> response = new java.util.HashMap<>();
        response.put("success", true);
        return Result.success(response);
    }
}
