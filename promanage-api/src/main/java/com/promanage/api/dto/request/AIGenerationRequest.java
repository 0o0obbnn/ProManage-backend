package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@Schema(description = "AI生成测试用例请求")
public class AIGenerationRequest {

    @NotNull(message = "项目ID不能为空")
    @Schema(description = "项目ID", example = "7")
    private Long projectId;

    @NotBlank(message = "Swagger文档内容不能为空")
    @Schema(description = "Base64编码的Swagger JSON或YAML", example = "base64-encoded-swagger-json-or-yaml")
    private String swaggerContent;

    @Schema(description = "可选：补充需求文档", example = "用户管理模块需求...")
    private String requirementDoc;

    @Schema(description = "生成配置")
    private AIGenerationConfig config;

    @Data
    @Accessors(chain = true)
    @Schema(description = "AI生成配置")
    public static class AIGenerationConfig {
        @Schema(description = "模型名称", example = "qwen-plus")
        private String model;

        @Schema(description = "最大Tokens", example = "4000")
        private Integer maxTokens;

        @Schema(description = "超时时间(ms)", example = "30000")
        private Integer timeoutMs;
    }
}
