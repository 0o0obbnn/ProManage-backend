package com.promanage.service.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 更新 Webhook 请求（全字段可选）
 */
@Data
public class UpdateWebhookRequest {

    @Size(max = 100, message = "name最长100字符")
    private String name;

    @Pattern(regexp = "^https://\\S+$", message = "url必须为 https 地址")
    @Size(max = 500, message = "url最长500字符")
    private String url;

    @Size(max = 128, message = "secret最长128字符")
    private String secret;

    @Pattern(regexp = "^\\*|[a-z_.:,-]+$", message = "events格式不合法")
    private String events;

    @Pattern(regexp = "^(ENABLED|DISABLED)$", message = "status只允许 ENABLED/DISABLED")
    private String status;
}
