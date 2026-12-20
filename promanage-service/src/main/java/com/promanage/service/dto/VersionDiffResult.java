package com.promanage.service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 文档版本差异比较结果
 * <p>
 * 服务层返回的版本差异比较数据，包含逐行变更明细和汇总统计。
 * 对于文本内容(markdown/html/rich_text)执行逐行差异比较；
 * 对于非文本内容(二进制文件)仅比较元数据差异。
 * </p>
 *
 * @author ProManage Team
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VersionDiffResult {

    private String fromVersion;
    private String toVersion;
    private String fromContent;
    private String toContent;
    private List<DiffChange> changes;
    private DiffSummary summary;

    /**
     * 是否为文本内容的比较（非二进制元数据比较）
     */
    private boolean textContent;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DiffChange {
        private String type;
        private int lineNumber;
        private String content;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DiffSummary {
        private int addedLines;
        private int removedLines;
        private int modifiedLines;
    }
}
