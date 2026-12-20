package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.ILicenseService;
import com.promanage.service.dto.request.LicenseActivateRequest;
import com.promanage.service.dto.request.LicenseRenewRequest;
import com.promanage.service.dto.response.LicenseOverviewResponse;
import com.promanage.service.entity.License;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 许可证管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/licenses")
@RequiredArgsConstructor
@Tag(name = "许可证管理", description = "许可证激活/续期/收回与配额概览")
public class LicenseController {

    private final ILicenseService licenseService;

    @GetMapping("/organizations/{organizationId}")
    @PreAuthorize("hasAuthority('org:view')")
    @Operation(summary = "获取组织许可证概览")
    public Result<LicenseOverviewResponse> getOverview(
            @Parameter(description = "组织ID") @PathVariable final Long organizationId) {
        return Result.success(licenseService.getOverview(organizationId));
    }

    @PostMapping("/organizations/{organizationId}/activate")
    @PreAuthorize("hasAuthority('org:update')")
    @Operation(summary = "手动激活许可证")
    public Result<License> activate(
            @Parameter(description = "组织ID") @PathVariable final Long organizationId,
            @Valid @RequestBody final LicenseActivateRequest request) {
        final Long operatorId = requireCurrentUserId();
        log.info("激活组织许可证, organizationId={}, operatorId={}", organizationId, operatorId);
        return Result.success(licenseService.activateLicense(organizationId, request, operatorId));
    }

    @PostMapping("/organizations/{organizationId}/renew")
    @PreAuthorize("hasAuthority('org:update')")
    @Operation(summary = "手动续期许可证")
    public Result<License> renew(
            @Parameter(description = "组织ID") @PathVariable final Long organizationId,
            @Valid @RequestBody final LicenseRenewRequest request) {
        final Long operatorId = requireCurrentUserId();
        log.info("续期组织许可证, organizationId={}, operatorId={}", organizationId, operatorId);
        return Result.success(licenseService.renewLicense(organizationId, request, operatorId));
    }

    @PostMapping("/organizations/{organizationId}/revoke")
    @PreAuthorize("hasAuthority('org:update')")
    @Operation(summary = "手动收回许可证")
    public Result<License> revoke(
            @Parameter(description = "组织ID") @PathVariable final Long organizationId) {
        final Long operatorId = requireCurrentUserId();
        log.info("收回组织许可证, organizationId={}, operatorId={}", organizationId, operatorId);
        return Result.success(licenseService.revokeLicense(organizationId, operatorId));
    }

    private Long requireCurrentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    }
}
