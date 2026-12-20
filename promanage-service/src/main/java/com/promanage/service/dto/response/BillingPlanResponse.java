package com.promanage.service.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 计费套餐目录响应（M4 计费最小可用）。
 * 套餐配额与 LicenseQuotaAspect 的硬编码映射保持一致（FREE 5/50/100，付费套餐不限）。
 */
@Data
@Builder
@Schema(description = "计费套餐")
public class BillingPlanResponse {

    @Schema(description = "套餐代码", example = "PROFESSIONAL")
    private String code;

    @Schema(description = "展示名", example = "专业版")
    private String name;

    @Schema(description = "月价格（元，0=免费，-1=联系销售）", example = "149")
    private Integer priceCnyPerMonth;

    @Schema(description = "席位上限（-1=不限）", example = "50")
    private Integer maxSeats;

    @Schema(description = "项目数上限（-1=不限）", example = "100")
    private Integer maxProjects;

    @Schema(description = "文档数上限（-1=不限）", example = "5000")
    private Integer maxDocuments;

    @Schema(description = "任务数上限（-1=不限）", example = "10000")
    private Integer maxTasks;

    @Schema(description = "文件存储配额（GB）", example = "100")
    private Integer storageGb;

    @Schema(description = "特性清单")
    private List<String> features;

    public static final int UNLIMITED = -1;
    public static final int CONTACT_SALES = -1;
}
