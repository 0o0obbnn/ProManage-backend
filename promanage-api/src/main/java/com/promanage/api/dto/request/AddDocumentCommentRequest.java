package com.promanage.api.dto.request;

import lombok.Data;

/**
 * 新增文档评论/批注请求体（替代 {@code Map<String, Object>} payload）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO。
 * 端点允许空 body（兼容旧前端，content/commentType 有默认值），
 * 且 SUGGESTION 类型下 originalText+suggestedText 的条件必填涉及跨字段约束，
 * 由 Controller 方法体校验，因此字段均可空、不加 {@code @Valid}。
 * </p>
 */
@Data
public class AddDocumentCommentRequest {

    /** 评论内容；未提供时按空串处理 */
    private String content;

    /** 评论类型：NORMAL（默认）或 SUGGESTION（批注建议） */
    private String commentType;

    /** 批注原文（commentType=SUGGESTION 时必填） */
    private String originalText;

    /** 批注建议文本（commentType=SUGGESTION 时必填） */
    private String suggestedText;

    /** 批注锚点（可选） */
    private String annotationAnchor;
}
