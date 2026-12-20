package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 更新角色权限请求体（替代 {@code Map<String, Object>} payload）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 用于 {@code PUT /admin/roles/{roleId}/permissions}。原请求体可空（{@code required = false}），
 * 业务支持「按 ID 列表」或「按权限码列表」二选一解析，两者均可空，故未加 {@code @NotNull}。
 * </p>
 */
@Data
@Schema(description = "更新角色权限请求")
public class UpdateRolePermissionsRequest {

    @Schema(description = "权限 ID 列表（优先解析）", example = "[1, 2, 3]")
    private List<Long> permissionIds;

    @Schema(description = "权限码列表（permissionIds 为空时按码解析）", example = "[\"project:view\", \"task:edit\"]")
    private List<String> permissionCodes;
}
