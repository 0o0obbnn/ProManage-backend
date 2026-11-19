package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IApiTokenService;
import com.promanage.service.dto.request.CreateApiTokenRequest;
import com.promanage.service.dto.response.ApiTokenCreatedResponse;
import com.promanage.service.entity.ApiToken;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 开放平台 API Token 管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/open-platform/tokens")
@RequiredArgsConstructor
@Tag(name = "开放平台-API Token", description = "API Token 签发/吊销/删除（组织级，明文仅签发时返回一次）")
public class ApiTokenController {

    private final IApiTokenService apiTokenService;

    @GetMapping
    @PreAuthorize("hasAuthority('token:view')")
    @Operation(summary = "列出当前组织的 API Token")
    public Result<List<ApiToken>> list() {
        return Result.success(apiTokenService.listByOrganization(requireCurrentOrganizationId()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('token:manage')")
    @Operation(summary = "签发 API Token（明文仅本次返回）")
    public Result<ApiTokenCreatedResponse> create(@Valid @RequestBody final CreateApiTokenRequest request) {
        final Long orgId = requireCurrentOrganizationId();
        final Long userId = requireCurrentUserId();
        log.info("签发 API Token, organizationId={}, userId={}", orgId, userId);
        return Result.success(apiTokenService.create(orgId, userId, request));
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("hasAuthority('token:manage')")
    @Operation(summary = "吊销 API Token")
    public Result<ApiToken> revoke(@PathVariable final Long id) {
        final Long orgId = requireCurrentOrganizationId();
        final Long userId = requireCurrentUserId();
        return Result.success(apiTokenService.revoke(orgId, id, userId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('token:manage')")
    @Operation(summary = "删除 API Token")
    public Result<Void> delete(@PathVariable final Long id) {
        final Long orgId = requireCurrentOrganizationId();
        final Long userId = requireCurrentUserId();
        apiTokenService.delete(orgId, id, userId);
        return Result.success(null);
    }

    private Long requireCurrentOrganizationId() {
        return SecurityUtils.getCurrentOrganizationId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "无法解析当前组织"));
    }

    private Long requireCurrentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    }
}
