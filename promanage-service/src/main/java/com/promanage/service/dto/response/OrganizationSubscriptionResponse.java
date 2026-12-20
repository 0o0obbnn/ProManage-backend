package com.promanage.service.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 组织订阅状态响应（M4 计费最小可用）
 */
@Data
@Builder
@Schema(description = "组织订阅状态")
public class OrganizationSubscriptionResponse {

    @Schema(description = "组织ID")
    private Long organizationId;

    @Schema(description = "当前订阅计划（tb_organization.subscription_plan）", example = "PROFESSIONAL")
    private String plan;

    @Schema(description = "订阅到期时间")
    private String expiresAt;

    @Schema(description = "License 套餐类型（配额生效依据）", example = "PROFESSIONAL")
    private String licensePlanType;

    @Schema(description = "License 状态", example = "ACTIVE")
    private String licenseStatus;

    @Schema(description = "License 席位配额")
    private Integer licenseSeatsQuota;

    @Schema(description = "License 有效期")
    private String licenseValidUntil;

    @Schema(description = "当前项目数（配额口径）")
    private Long usedProjects;

    @Schema(description = "当前文档数（配额口径）")
    private Long usedDocuments;

    @Schema(description = "当前任务数（配额口径）")
    private Long usedTasks;
}
