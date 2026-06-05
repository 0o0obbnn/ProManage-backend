package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "创建安全策略请求")
public class PolicyCreateRequest {

    @NotBlank(message = "策略名称不能为空")
    @Schema(description = "策略名称", example = "密码复杂度策略", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "作用域：GLOBAL/USER_SESSION/DOCUMENT等", example = "GLOBAL")
    private String scope;

    @Schema(description = "风险等级：LOW/MEDIUM/HIGH/CRITICAL", example = "MEDIUM")
    private String riskLevel;
}
