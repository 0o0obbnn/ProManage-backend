package com.promanage.api.dto.request;

import lombok.Data;

/**
 * 创建文档版本请求体（替代 {@code Map<String, Object>} payload）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO。
 * 端点允许空 body，未提供 changeLog 时使用默认值，因此字段可空、不加 {@code @Valid}。
 * </p>
 */
@Data
public class CreateDocumentVersionRequest {

    /** 变更说明；为空时使用默认 "manual version checkpoint" */
    private String changeLog;
}
