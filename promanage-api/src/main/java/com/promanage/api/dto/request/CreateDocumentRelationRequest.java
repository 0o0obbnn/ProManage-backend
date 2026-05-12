package com.promanage.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateDocumentRelationRequest {

    @NotNull(message = "目标文档ID不能为空")
    private Long targetDocumentId;

    @NotBlank(message = "关联类型不能为空")
    private String relationType;

    private String description;
}
