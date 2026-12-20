package com.promanage.api.dto.request;

import com.promanage.common.enums.Priority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 创建变更请求请求DTO
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-03
 */
@Data
@Schema(description = "创建变更请求请求")
public class CreateChangeRequestRequest {

    @NotBlank(message = "变更标题不能为空")
    @Size(max = 500, message = "变更标题长度不能超过500个字符")
    @Schema(description = "变更标题", example = "用户界面重新设计", requiredMode = Schema.RequiredMode.REQUIRED)
    private String title;

    @NotBlank(message = "变更描述不能为空")
    @Size(max = 2000, message = "变更描述长度不能超过2000个字符")
    @Schema(description = "变更详细描述", example = "重新设计用户登录界面，提升用户体验", requiredMode = Schema.RequiredMode.REQUIRED)
    private String description;

    @NotBlank(message = "变更原因不能为空")
    @Size(max = 1000, message = "变更原因长度不能超过1000个字符")
    @Schema(description = "变更原因", example = "当前界面用户体验不佳，需要根据新需求重新设计", requiredMode = Schema.RequiredMode.REQUIRED)
    private String reason;

    @Schema(description = "变更优先级 (1-低, 2-中, 3-高, 4-紧急)", example = "MEDIUM")
    private Priority priority = Priority.MEDIUM;

    @Schema(description = "影响程度 (LOW-低, MEDIUM-中, HIGH-高, CRITICAL-关键)", example = "MEDIUM")
    private String impactLevel = "MEDIUM";

    @Schema(description = "指派人ID", example = "1")
    private Long assigneeId;

    @Schema(description = "审核人ID", example = "2")
    private Long reviewerId;

    @Schema(description = "预估工时（小时）", example = "16")
    private Integer estimatedEffort;

    @Schema(description = "建议实施日期", example = "2025-10-15")
    private LocalDate implementationDate;

    @Schema(description = "标签，多个标签用逗号分隔", example = "UI,用户体验,前端")
    private String tags;

    @Schema(description = "回滚计划", example = "1.恢复数据库备份 2.切回旧版本镜像")
    private String rollbackPlan;

    @Schema(description = "测试策略", example = "在预发环境演练升级+回滚全流程")
    private String testStrategy;

    @Schema(description = "影响分析", example = "影响核心交易链路，需低峰期执行")
    private String impactAnalysis;

    @Schema(description = "变更类型", example = "DATABASE")
    private String changeType;
}