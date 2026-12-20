package com.promanage.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.dto.request.UpdateRolePermissionsRequest;
import com.promanage.common.domain.Result;
import com.promanage.common.entity.User;
import com.promanage.service.dto.response.PermissionResponse;
import com.promanage.service.dto.response.PermissionTreeResponse;
import com.promanage.service.entity.AuditLog;
import com.promanage.service.entity.Permission;
import com.promanage.service.entity.Role;
import com.promanage.service.IAuditLogService;
import com.promanage.service.IPermissionService;
import com.promanage.service.IRoleService;
import com.promanage.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "管理员视图兼容接口", description = "前端 admin 视图对齐后的真实路由")
public class AdminController {

    private final IRoleService roleService;
    private final IPermissionService permissionService;
    private final IAuditLogService auditLogService;
    private final IUserService userService;
    private final ObjectMapper objectMapper;

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('permission:view')")
    @Operation(summary = "角色列表")
    public Result<List<Map<String, Object>>> getRoleList() {
        final List<Role> roles = roleService.listAll();
        final List<Map<String, Object>> result = roles.stream().map(this::toRoleItem).toList();
        return Result.success(result);
    }

    @GetMapping("/roles/{roleId}/permissions")
    @PreAuthorize("hasAuthority('permission:view')")
    @Operation(summary = "角色权限树")
    public Result<List<Map<String, Object>>> getRolePermissions(@PathVariable final Long roleId) {
        final Set<String> selectedCodes = roleService.getRolePermissions(roleId).stream()
                .map(Permission::getPermissionCode)
                .filter(Objects::nonNull)
                .collect(LinkedHashSet::new, Set::add, Set::addAll);
        final List<PermissionTreeResponse> tree = permissionService.getPermissionTree();
        final List<Map<String, Object>> payload = tree.stream()
                .map(node -> toPermissionNode(node, selectedCodes))
                .toList();
        return Result.success(payload);
    }

    @PutMapping("/roles/{roleId}/permissions")
    @PreAuthorize("hasAuthority('permission:assign')")
    @Operation(summary = "更新角色权限")
    public Result<Map<String, Object>> updateRolePermissions(@PathVariable final Long roleId,
                                                             @RequestBody(required = false) final UpdateRolePermissionsRequest payload) {
        List<Long> permissionIds = payload == null || payload.getPermissionIds() == null
                ? List.of() : payload.getPermissionIds();
        if (permissionIds.isEmpty()) {
            permissionIds = resolvePermissionIdsByCode(payload);
        }
        roleService.assignPermissions(roleId, permissionIds);
        return Result.success(Map.of("success", true));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAuthority('audit:view')")
    @Operation(summary = "审计日志分页")
    public Result<Map<String, Object>> getAuditLogs(
            @RequestParam(defaultValue = "1") final int page,
            @RequestParam(defaultValue = "20") final int pageSize,
            @RequestParam(required = false) String actorName,
            @RequestParam(required = false) final String action,
            @RequestParam(required = false) final String resourceType,
            @RequestParam(required = false) final String startAt,
            @RequestParam(required = false) final String endAt) {
        final int safePage = Math.max(1, page);
        final int safePageSize = Math.max(1, pageSize);
        final Page<AuditLog> pageParam = new Page<>(safePage, safePageSize);
        final LambdaQueryWrapper<AuditLog> wrapper = new LambdaQueryWrapper<AuditLog>()
                .orderByDesc(AuditLog::getOccurredAt)
                .orderByDesc(AuditLog::getAuditId);

        // 筛选条件（AuditLog 无 actorName 字段，保留参数兼容前端但不参与过滤）
        // if (actorName != null && !actorName.isEmpty()) { ... }
        if (action != null && !action.isEmpty()) {
            wrapper.eq(AuditLog::getAction, action);
        }
        if (resourceType != null && !resourceType.isEmpty()) {
            wrapper.eq(AuditLog::getResourceType, resourceType);
        }
        if (startAt != null && !startAt.isEmpty()) {
            wrapper.ge(AuditLog::getOccurredAt, LocalDateTime.parse(startAt));
        }
        if (endAt != null && !endAt.isEmpty()) {
            wrapper.le(AuditLog::getOccurredAt, LocalDateTime.parse(endAt));
        }

        final Page<AuditLog> pageResult = auditLogService.queryAuditLogs(pageParam, wrapper);
        final List<Map<String, Object>> list = pageResult.getRecords().stream().map(this::toAuditItem).toList();
        return Result.success(toPageResult(list, safePage, safePageSize, pageResult.getTotal()));
    }

    @GetMapping("/audit-logs/{logId}")
    @PreAuthorize("hasAuthority('audit:view')")
    @Operation(summary = "审计日志详情")
    public Result<Map<String, Object>> getAuditLogDetail(@PathVariable final Long logId) {
        final AuditLog auditLog = auditLogService.getAuditLogById(logId);
        if (auditLog == null) {
            return Result.error(404, "审计日志不存在");
        }
        final Map<String, Object> detail = new LinkedHashMap<>(toAuditItem(auditLog));
        detail.put("beforeJson", parsePayload(auditLog.getBeforePayload()));
        detail.put("afterJson", parsePayload(auditLog.getAfterPayload()));
        return Result.success(detail);
    }

    private Map<String, Object> toRoleItem(final Role role) {
        final Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", role.getId());
        item.put("roleCode", role.getRoleCode());
        item.put("roleName", role.getRoleName());
        item.put("description", role.getDescription());
        return item;
    }

    private Map<String, Object> toPermissionNode(final PermissionTreeResponse node, final Set<String> selectedCodes) {
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("code", node.getPermissionCode());
        result.put("name", node.getPermissionName());
        result.put("checked", selectedCodes.contains(node.getPermissionCode()));
        final List<PermissionTreeResponse> children = node.getChildren() == null ? List.of() : node.getChildren();
        if (!children.isEmpty()) {
            result.put("children", children.stream()
                    .map(child -> toPermissionNode(child, selectedCodes))
                    .toList());
        }
        return result;
    }

    private List<Long> resolvePermissionIdsByCode(final UpdateRolePermissionsRequest payload) {
        if (payload == null || payload.getPermissionCodes() == null) {
            return List.of();
        }
        final Set<String> codeSet = new LinkedHashSet<>();
        for (final String code : payload.getPermissionCodes()) {
            if (code != null && !code.isBlank()) {
                codeSet.add(code);
            }
        }
        if (codeSet.isEmpty()) {
            return List.of();
        }
        final List<PermissionResponse> allPermissions = permissionService.listAllPermissions();
        final List<Long> ids = new ArrayList<>();
        for (final PermissionResponse permission : allPermissions) {
            if (permission != null && codeSet.contains(permission.getPermissionCode())) {
                ids.add(permission.getId());
            }
        }
        return ids;
    }

    private Map<String, Object> toAuditItem(final AuditLog log) {
        String actorName = "system";
        if (log.getActorId() != null) {
            final User actor = userService.findById(log.getActorId());
            if (actor != null && actor.getUsername() != null && !actor.getUsername().isBlank()) {
                actorName = actor.getUsername();
            }
        }

        final Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", log.getAuditId());
        item.put("actorName", actorName);
        item.put("action", log.getAction());
        item.put("resourceType", log.getResourceType());
        item.put("resourceId", log.getResourceId());
        item.put("result", log.getResult());
        item.put("traceId", log.getPayloadHash() == null ? "AUDIT-" + log.getAuditId() : log.getPayloadHash());
        item.put("ipAddress", log.getIpAddress());
        item.put("userAgent", log.getUserAgent());
        item.put("createdAt", formatDateTime(log.getOccurredAt()));
        return item;
    }

    private String formatDateTime(final LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private Map<String, Object> toPageResult(final List<Map<String, Object>> list, final int page, final int pageSize, final long total) {
        final int totalPages = (int) Math.ceil(total / (double) Math.max(1, pageSize));
        final Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", list);
        data.put("total", total);
        data.put("page", page);
        data.put("pageSize", pageSize);
        data.put("totalPages", totalPages);
        return data;
    }

    private Object parsePayload(final String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(payload, Object.class);
        } catch (Exception e) {
            return payload;
        }
    }
}
