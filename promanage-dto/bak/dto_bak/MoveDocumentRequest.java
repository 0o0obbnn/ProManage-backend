package com.promanage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 移动文档请求DTO
 * <p>
 * 目标文件夹 ID 既可通过 {@code targetFolderId} 传入，也可通过 {@code folderId} 兼容传入。
 * 二者均存在时优先使用 {@code targetFolderId}。
 * </p>
 *
 * @author ProManage Team
 */
@Data
@Schema(description = "移动文档请求")
public class MoveDocumentRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 目标文件夹ID (首选字段)
     */
    @Schema(description = "目标文件夹ID (首选字段)", example = "5")
    private Long targetFolderId;

    /**
     * 目标文件夹ID (兼容字段)
     */
    @Schema(description = "目标文件夹ID (兼容字段)", example = "5")
    private Long folderId;
}
