package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 标签响应DTO
 *
 * @author ProManage Team
 * @since 2025-10-09
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "标签响应")
public class TagResponse {

    @Schema(description = "标签ID", example = "1")
    private Long id;

    @Schema(description = "标签名称", example = "前端")
    private String name;

    @Schema(description = "标签颜色 (Hex)", example = "#1890ff")
    private String color;

    @Schema(description = "标签图标", example = "tag")
    private String icon;

    @Schema(description = "所属项目ID (可选)", example = "1")
    private Long projectId;

    @Schema(description = "使用次数", example = "42")
    private Integer usageCount;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
