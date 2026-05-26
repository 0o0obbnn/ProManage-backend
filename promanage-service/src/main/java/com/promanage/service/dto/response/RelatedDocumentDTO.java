package com.promanage.service.dto.response;

import com.promanage.service.entity.Document;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 相关文档推荐结果，包含文档实体及推荐原因元数据
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelatedDocumentDTO {

    private Document document;

    /**
     * 推荐原因元数据（仅标签推荐关联有值）
     */
    private RecommendationReason recommendationReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecommendationReason {
        private String algorithm;
        private List<String> matchedSignals;
        private Double confidenceScore;
    }
}
