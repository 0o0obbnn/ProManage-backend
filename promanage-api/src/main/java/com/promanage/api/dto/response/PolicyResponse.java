package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "安全策略响应")
public class PolicyResponse {

    @Schema(description = "安全策略ID", example = "1")
    private Long id;

    @Schema(description = "策略名称", example = "密码复杂度策略")
    private String name;

    @Schema(description = "作用域：GLOBAL/USER_SESSION/DOCUMENT等", example = "GLOBAL")
    private String scope;

    @Schema(description = "风险等级：LOW/MEDIUM/HIGH/CRITICAL", example = "MEDIUM")
    private String riskLevel;

    @Schema(description = "是否启用", example = "true")
    private Boolean enabled;

    @Schema(description = "最后更新时间", example = "2026-05-28T00:00:00")
    private String updatedAt;
}
