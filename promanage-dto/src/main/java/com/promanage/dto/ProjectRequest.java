package com.promanage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.LocalDate;

/**
 * 创建项目请求DTO
 * <p>
 * 用于创建新项目，包含项目的基本信息和配置
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 */
@Data
@Schema(description = "创建项目请求")
public class ProjectRequest {

    @NotBlank(message = "项目名称不能为空")
    @Size(max = 100, message = "项目名称长度不能超过100个字符")
    @Schema(description = "项目名称", example = "ProManage项目管理系统", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @NotBlank(message = "项目编码不能为空")
    @Size(max = 50, message = "项目编码长度不能超过50个字符")
    @Pattern(regexp = "^[A-Z0-9_]+$", message = "项目编码只能包含大写字母、数字和下划线")
    @Schema(description = "项目编码", example = "PROMANAGE_V2", requiredMode = Schema.RequiredMode.REQUIRED)
    private String code;

    @Size(max = 500, message = "项目描述长度不能超过500个字符")
    @Schema(description = "项目描述", example = "智能项目管理系统后端服务")
    private String description;

    @NotNull(message = "项目负责人不能为空")
    @Schema(description = "项目负责人ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long ownerId;

    @Schema(description = "计划开始日期", example = "2025-01-01")
    private LocalDate startDate;

    @Schema(description = "计划结束日期", example = "2025-12-31")
    private LocalDate endDate;

    @Size(max = 200, message = "项目图标长度不能超过200个字符")
    @Schema(description = "项目图标", example = "project-icon.png")
    private String icon;

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "颜色格式不正确，应为#RRGGBB格式")
    @Schema(description = "项目颜色（十六进制）", example = "#1890FF")
    private String color;

    @Schema(description = "项目类型：WEB, APP, SYSTEM, OTHER", example = "WEB")
    private String type;

    @Schema(description = "项目优先级：1-低，2-中，3-高，4-紧急", example = "2")
    private Integer priority;
}
