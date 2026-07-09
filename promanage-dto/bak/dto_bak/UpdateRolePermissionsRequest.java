package com.promanage.dto;

import lombok.Data;

import java.util.List;

/**
 * 更新角色权限请求 DTO
 * <p>
 * 用于 {@code AdminController.updateRolePermissions} 接口，
 * 替代原来的 {@code Map<String, Object>}。
 * </p>
 * <p>
 * 业务规则：{@code permissionIds} 与 {@code permissionCodes} 至少需提供一个
 * （由 Controller 层校验）。两者均为可选字段，故此处不加字段级 {@code @NotNull}。
 * </p>
 */
@Data
public class UpdateRolePermissionsRequest {

    /** 按 ID 指定权限集合（优先使用） */
    private List<Long> permissionIds;

    /** 按权限码指定权限集合（当 permissionIds 为空时回退使用） */
    private List<String> permissionCodes;
}
