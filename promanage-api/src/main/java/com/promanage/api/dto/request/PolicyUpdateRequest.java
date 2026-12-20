package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "更新安全策略请求")
public class PolicyUpdateRequest {

    @Schema(description = "策略名称", example = "密码复杂度策略")
    private String name;

    @Schema(description = "作用域：GLOBAL/USER_SESSION/DOCUMENT等", example = "GLOBAL")
    private String scope;

    @Schema(description = "风险等级：LOW/MEDIUM/HIGH/CRITICAL", example = "MEDIUM")
    private String riskLevel;
}
