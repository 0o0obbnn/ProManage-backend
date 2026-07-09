package com.promanage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 创建文档版本请求DTO
 *
 * @author ProManage Team
 */
@Data
@Schema(description = "创建文档版本请求")
public class CreateDocumentVersionRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 变更说明 (可选，缺省时使用默认说明)
     */
    @Schema(description = "变更说明", example = "manual version checkpoint")
    private String changeLog;
}
