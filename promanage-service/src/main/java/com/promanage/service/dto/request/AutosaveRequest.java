package com.promanage.service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 文档自动保存请求DTO
 * <p>
 * 用于在线编辑时的自动保存，不创建版本记录，不强制要求 changelog。
 * 仅更新 title 和 content 两个字段。
 * </p>
 *
 * @author ProManage Team
 */
@Data
@Schema(description = "文档自动保存请求")
public class AutosaveRequest {

    /**
     * 文档标题
     */
    @Size(max = 200, message = "文档标题长度不能超过200个字符")
    @Schema(description = "文档标题", example = "用户管理模块需求文档")
    private String title;

    /**
     * 文档内容（支持Markdown格式或富文本）
     */
    @Schema(description = "文档内容（支持Markdown）", example = "# 自动保存的内容...")
    private String content;
}
