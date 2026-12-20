package com.promanage.service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 编辑会话心跳请求
 * <p>
 * 用于维持编辑会话活跃状态并检测版本冲突
 * </p>
 */
@Data
@Schema(description = "编辑会话心跳请求")
public class HeartbeatEditSessionRequest {

    @Schema(description = "客户端已知文档版本号（乐观锁版本）", example = "1")
    private Long clientVersion;
}
