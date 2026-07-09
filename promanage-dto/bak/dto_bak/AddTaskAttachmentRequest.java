package com.promanage.dto;

import lombok.Data;

/**
 * 上传任务附件请求 DTO
 * <p>
 * 用于 {@code TaskActionController.addTaskAttachment} 接口（兼容路径），
 * 替代原来的 {@code Map<String, Object>}。
 * </p>
 * <p>
 * 各字段均保留原 Map 抽取时的缺省行为：name/url/mimeType 为空时回退到默认值，
 * 故此处不加字段级 {@code @NotBlank}，由 Controller 层实现默认值。
 * </p>
 */
@Data
public class AddTaskAttachmentRequest {

    /** 附件名称 */
    private String name;

    /** 附件访问 URL / 路径 */
    private String url;

    /** 文件大小（字节） */
    private Long size;

    /** MIME 类型 */
    private String mimeType;
}
