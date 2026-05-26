package com.promanage.service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 开始编辑会话请求
 * <p>
 * 用于初始化文档在线编辑会话
 * </p>
 */
@Data
@Schema(description = "开始编辑会话请求")
public class StartEditSessionRequest {

    @Schema(description = "所属项目ID", example = "1")
    private Long projectId;
}
