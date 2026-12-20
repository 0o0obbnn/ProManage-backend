package com.promanage.api.dto.request;

import lombok.Data;

import java.util.List;

/**
 * 更新文档标签请求体（替代 {@code Map<String, Object>} payload）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO。
 * 端点允许空 body（兼容旧前端），因此字段均可空、不加 {@code @Valid}。
 * </p>
 */
@Data
public class UpdateDocumentTagsRequest {

    /** 标签名称列表；为空或不提供时清空标签 */
    private List<String> tags;
}
