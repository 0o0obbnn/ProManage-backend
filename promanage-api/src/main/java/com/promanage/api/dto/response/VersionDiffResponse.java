package com.promanage.api.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 文档版本差异比较响应DTO
 * <p>
 * 返回两个版本之间的差异信息，包括逐行变更和汇总统计
 * </p>
 *
 * @author ProManage Team
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文档版本差异比较响应")
public class VersionDiffResponse {

    @JsonProperty("from_version")
    @Schema(description = "源版本号", example = "1.0")
    private String fromVersion;

    @JsonProperty("to_version")
    @Schema(description = "目标版本号", example = "1.1")
    private String toVersion;

    @JsonProperty("from_content")
    @Schema(description = "源版本完整内容")
    private String fromContent;

    @JsonProperty("to_content")
    @Schema(description = "目标版本完整内容")
    private String toContent;

    @Schema(description = "变更明细列表")
    private List<DiffChange> changes;

    @Schema(description = "变更汇总统计")
    private DiffSummary summary;

    /**
     * 单行变更记录
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "单行变更记录")
    public static class DiffChange {

        @Schema(description = "变更类型: ADDED-新增行, REMOVED-删除行, MODIFIED-修改行", example = "ADDED")
        private String type;

        @JsonProperty("line_number")
        @Schema(description = "变更所在行号", example = "5")
        private int lineNumber;

        @Schema(description = "变更行的内容", example = "新增的需求描述")
        private String content;
    }

    /**
     * 变更汇总统计
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "变更汇总统计")
    public static class DiffSummary {

        @JsonProperty("added_lines")
        @Schema(description = "新增行数", example = "3")
        private int addedLines;

        @JsonProperty("removed_lines")
        @Schema(description = "删除行数", example = "1")
        private int removedLines;

        @JsonProperty("modified_lines")
        @Schema(description = "修改行数", example = "2")
        private int modifiedLines;
    }
}
