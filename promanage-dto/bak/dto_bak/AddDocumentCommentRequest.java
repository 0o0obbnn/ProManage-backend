package com.promanage.dto;

import lombok.Data;

/**
 * 新增文档评论 / 批注建议请求 DTO
 * <p>
 * 用于 {@code DocumentCommentController.addDocumentComment} 接口，
 * 替代原来的 {@code Map<String, Object>}。
 * </p>
 * <p>
 * {@code commentType=NORMAL}（缺省）时为普通评论；
 * {@code commentType=SUGGESTION} 时为批注建议，需同时提供
 * {@code originalText} 与 {@code suggestedText}（由 Controller 层校验）。
 * 各字段均不加字段级 {@code @NotBlank}，以兼容原 Map 的宽松缺省行为
 * （content 缺省为空串、commentType 缺省为 NORMAL）。
 * </p>
 */
@Data
public class AddDocumentCommentRequest {

    /** 评论内容 */
    private String content;

    /** 评论类型：NORMAL / SUGGESTION；缺省时由 Controller 回退为 NORMAL */
    private String commentType;

    /** 批注建议：原文片段（commentType=SUGGESTION 时必填） */
    private String originalText;

    /** 批注建议：建议替换文本（commentType=SUGGESTION 时必填） */
    private String suggestedText;

    /** 批注建议：锚点信息（如选区坐标 / DOM 范围） */
    private String annotationAnchor;
}
