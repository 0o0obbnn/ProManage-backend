package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建外部分享链接请求体（替代 {@code Map<String, Object>} body）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 用于 {@code POST /folders/{folderId}/shares/external}。字段均可空（{@code permissionLevel}
 * 缺省由 Controller 默认为 {@code "READ"}），故未加 {@code @NotNull}/{@code @NotBlank}。
 * </p>
 */
@Data
@Schema(description = "创建外部分享链接请求")
public class CreateExternalShareRequest {

    @Size(max = 20, message = "权限级别长度不能超过20个字符")
    @Schema(description = "权限级别（缺省 READ）", example = "READ")
    private String permissionLevel;

    @Schema(description = "过期时间（ISO 8601 字符串）", example = "2026-12-31T23:59:59")
    private String expiresAt;
}
