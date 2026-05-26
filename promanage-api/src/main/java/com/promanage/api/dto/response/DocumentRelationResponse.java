package com.promanage.api.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文档关联关系信息")
public class DocumentRelationResponse {

    @Schema(description = "关联关系ID", example = "501")
    private Long id;

    @JsonProperty("target_document")
    @Schema(description = "目标文档信息")
    private DocumentResponse targetDocument;

    @JsonProperty("relation_type")
    @Schema(description = "关联类型", example = "REFERENCES")
    private String relationType;

    @Schema(description = "关系描述", example = "参考测试用例文档")
    private String description;

    @JsonProperty("created_by")
    @Schema(description = "创建者信息")
    private DocumentUserSummary createdBy;

    @JsonProperty("created_at")
    @Schema(description = "创建时间", example = "2025-09-25T09:00:00")
    private LocalDateTime createdAt;

    @JsonProperty("recommendation_reason")
    @Schema(description = "推荐原因元数据（仅标签推荐关联有值）")
    private RecommendationReason recommendationReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "推荐原因元数据")
    public static class RecommendationReason {

        @Schema(description = "推荐算法", example = "tag_overlap")
        private String algorithm;

        @Schema(description = "匹配信号列表", example = "[\"tag:api\", \"tag:backend\"]")
        private List<String> matchedSignals;

        @Schema(description = "置信度分数", example = "0.6")
        private Double confidenceScore;
    }
}
