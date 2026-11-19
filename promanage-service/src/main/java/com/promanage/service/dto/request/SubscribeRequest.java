package com.promanage.service.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 开通/变更组织订阅请求（M4 计费最小可用，无支付网关）
 */
@Data
@Schema(description = "开通组织订阅请求")
public class SubscribeRequest {

    @NotBlank(message = "plan不能为空")
    @Schema(description = "套餐代码：FREE/BASIC/PROFESSIONAL/ENTERPRISE", example = "PROFESSIONAL")
    private String plan;

    @Min(value = 1, message = "months 至少为 1 个月")
    @Max(value = 36, message = "months 最长 36 个月")
    @Schema(description = "订阅时长（月），FREE 套餐忽略", example = "12")
    private Integer months;
}
