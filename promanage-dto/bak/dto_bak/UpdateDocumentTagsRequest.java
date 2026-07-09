package com.promanage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 更新文档标签请求DTO
 *
 * @author ProManage Team
 */
@Data
@Schema(description = "更新文档标签请求")
public class UpdateDocumentTagsRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 标签列表 (不能为空)
     */
    @NotNull(message = "标签列表不能为空")
    @Schema(description = "标签列表", example = "[\"java\",\"spring\"]")
    private List<String> tags;
}
