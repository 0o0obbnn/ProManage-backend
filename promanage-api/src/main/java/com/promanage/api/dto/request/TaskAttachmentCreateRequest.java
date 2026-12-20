package com.promanage.api.dto.request;

import lombok.Data;

/**
 * 上传任务附件请求 DTO（替代 {@code Map<String, Object>}）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 字段名与原 Map key（name / url / size / mimeType）保持一致，前端 JSON 向后兼容。
 * 各字段均可空，原逻辑对缺失字段填充默认值。
 * </p>
 */
@Data
public class TaskAttachmentCreateRequest {

    /** 附件名称，可空（默认 attachment.txt） */
    private String name;

    /** 附件路径/URL，可空（默认由 name 推导） */
    private String url;

    /** 文件大小（字节），可空（默认 0） */
    private Long size;

    /** MIME 类型，可空（默认 application/octet-stream） */
    private String mimeType;
}
