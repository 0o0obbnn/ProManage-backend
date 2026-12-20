package com.promanage.api.controller;

import com.promanage.api.dto.request.PolicyCreateRequest;
import com.promanage.api.dto.request.PolicyUpdateRequest;
import com.promanage.api.dto.response.PolicyResponse;
import com.promanage.common.domain.Result;
import com.promanage.service.entity.SecurityPolicy;
import com.promanage.service.ISecurityPolicyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/policies")
@RequiredArgsConstructor
@Tag(name = "安全策略管理", description = "安全策略管理接口")
public class PolicyController {

    private final ISecurityPolicyService securityPolicyService;

    @Data
    public static class StatusUpdateRequest {
        @NotNull(message = "启用状态不能为空")
        private Boolean enabled;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('policy:view')")
    @Operation(summary = "获取策略列表")
    public Result<List<PolicyResponse>> getPolicies() {
        log.info("获取安全策略列表");
        final List<SecurityPolicy> list = securityPolicyService.listPolicies();
        final List<PolicyResponse> responses = list.stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        return Result.success(responses);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('policy:manage')")
    @Operation(summary = "创建安全策略")
    public Result<PolicyResponse> createPolicy(@Valid @RequestBody final PolicyCreateRequest request) {
        log.info("创建安全策略: {}", request.getName());
        final SecurityPolicy policy = new SecurityPolicy();
        policy.setName(request.getName());
        policy.setScope(request.getScope() != null ? request.getScope() : "GLOBAL");
        policy.setRiskLevel(request.getRiskLevel() != null ? request.getRiskLevel() : "LOW");
        
        final SecurityPolicy created = securityPolicyService.createPolicy(policy);
        return Result.success(toResponse(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('policy:manage')")
    @Operation(summary = "更新安全策略")
    public Result<PolicyResponse> updatePolicy(@PathVariable final Long id, @Valid @RequestBody final PolicyUpdateRequest request) {
        log.info("更新安全策略, id={}", id);
        final SecurityPolicy policy = new SecurityPolicy();
        policy.setId(id);
        policy.setName(request.getName());
        policy.setScope(request.getScope());
        policy.setRiskLevel(request.getRiskLevel());

        final SecurityPolicy updated = securityPolicyService.updatePolicy(policy);
        return Result.success(toResponse(updated));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('policy:manage')")
    @Operation(summary = "更改安全策略状态")
    public Result<Map<String, Boolean>> updatePolicyStatus(@PathVariable final Long id, @Valid @RequestBody final StatusUpdateRequest request) {
        log.info("更改安全策略状态, id={}, enabled={}", id, request.getEnabled());
        securityPolicyService.updateStatus(id, request.getEnabled());

        final Map<String, Boolean> response = new HashMap<>();
        response.put("success", true);
        return Result.success(response);
    }

    private PolicyResponse toResponse(final SecurityPolicy policy) {
        if (policy == null) {
            return null;
        }
        return PolicyResponse.builder()
                .id(policy.getId())
                .name(policy.getName())
                .scope(policy.getScope())
                .riskLevel(policy.getRiskLevel())
                .enabled(policy.getEnabled())
                .updatedAt(policy.getUpdateTime() != null ? policy.getUpdateTime().toString() : null)
                .build();
    }
}
