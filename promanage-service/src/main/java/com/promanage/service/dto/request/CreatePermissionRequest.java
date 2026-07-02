package com.promanage.service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建权限请求DTO
 * <p>
 * 用于创建新的系统权限或菜单项
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-08
 */
@Data
@Schema(description = "创建权限请求")
public class CreatePermissionRequest {

    @NotBlank(message = "权限名称不能为空")
    @Size(max = 100, message = "权限名称长度不能超过100个字符")
    @Schema(description = "权限名称", example = "查看用户", requiredMode = Schema.RequiredMode.REQUIRED)
    private String permissionName;

    @NotBlank(message = "权限编码不能为空")
    @Size(max = 100, message = "权限编码长度不能超过100个字符")
    @Pattern(regexp = "^[a-z:_]+$", message = "权限编码只能包含小写字母、冒号和下划线")
    @Schema(description = "权限编码", example = "user:view", requiredMode = Schema.RequiredMode.REQUIRED)
    private String permissionCode;

    @NotBlank(message = "权限类型不能为空")
    @Pattern(regexp = "^(menu|button|api)$", message = "权限类型必须是menu、button或api")
    @Schema(description = "权限类型 (menu/button/api)", example = "api", requiredMode = Schema.RequiredMode.REQUIRED)
    private String type;

    @Size(max = 500, message = "API路径长度不能超过500个字符")
    @Schema(description = "API路径", example = "/api/users")
    private String url;

    @Size(max = 200, message = "路由路径长度不能超过200个字符")
    @Schema(description = "前端路由路径", example = "/system/user")
    private String path;

    @Size(max = 100, message = "组件名称长度不能超过100个字符")
    @Schema(description = "前端组件名称", example = "system/UserManagement")
    private String component;

    @Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS)$", message = "HTTP方法格式不正确")
    @Schema(description = "HTTP方法", example = "GET")
    private String method;

    @Schema(description = "父级权限ID", example = "0")
    private Long parentId;

    @Schema(description = "排序", example = "1")
    private Integer sort;

    @Size(max = 50, message = "图标长度不能超过50个字符")
    @Schema(description = "图标", example = "icon-user")
    private String icon;

    @Schema(description = "权限状态：DISABLED/ACTIVE（0-正常, 1-禁用）。保留 Integer 因 BeanUtils.copyProperties 目标为 Integer 实体，待 M2-07b 统一", example = "0")
    private Integer status;
}
