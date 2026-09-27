package com.promanage.api.dto.request;

import lombok.Data;

/**
 * 移动文档请求体（替代 {@code Map<String, Object>} payload）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO。
 * 接受 {@code targetFolderId} 或 {@code folderId}（二选一，前端兼容字段），
 * 由 Controller 方法体校验二者至少有一个非空，因此字段均可空、不加 {@code @Valid}。
 * </p>
 */
@Data
public class MoveDocumentRequest {

    /** 目标文件夹 ID（优先字段） */
    private Long targetFolderId;

    /** 目标文件夹 ID（兼容字段，与 targetFolderId 二选一） */
    private Long folderId;
}
