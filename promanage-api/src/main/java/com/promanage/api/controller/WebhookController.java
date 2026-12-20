package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IWebhookService;
import com.promanage.service.dto.request.CreateWebhookRequest;
import com.promanage.service.dto.request.UpdateWebhookRequest;
import com.promanage.service.entity.Webhook;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 开放平台 Webhook 管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/open-platform/webhooks")
@RequiredArgsConstructor
@Tag(name = "开放平台-Webhook", description = "出站 Webhook 配置管理（组织级）")
public class WebhookController {

    private final IWebhookService webhookService;

    @GetMapping
    @PreAuthorize("hasAuthority('webhook:view')")
    @Operation(summary = "列出当前组织的 Webhook")
    public Result<List<Webhook>> list() {
        return Result.success(webhookService.listByOrganization(requireCurrentOrganizationId()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('webhook:manage')")
    @Operation(summary = "创建 Webhook")
    public Result<Webhook> create(@Valid @RequestBody final CreateWebhookRequest request) {
        final Long orgId = requireCurrentOrganizationId();
        final Long operatorId = requireCurrentUserId();
        log.info("创建 Webhook, organizationId={}, operatorId={}", orgId, operatorId);
        return Result.success(webhookService.create(orgId, operatorId, request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('webhook:manage')")
    @Operation(summary = "更新 Webhook（含启停）")
    public Result<Webhook> update(
            @PathVariable final Long id,
            @Valid @RequestBody final UpdateWebhookRequest request) {
        final Long orgId = requireCurrentOrganizationId();
        final Long operatorId = requireCurrentUserId();
        return Result.success(webhookService.update(orgId, id, operatorId, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('webhook:manage')")
    @Operation(summary = "删除 Webhook")
    public Result<Void> delete(@PathVariable final Long id) {
        final Long orgId = requireCurrentOrganizationId();
        final Long operatorId = requireCurrentUserId();
        webhookService.delete(orgId, id, operatorId);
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
