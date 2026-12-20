package com.promanage.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建 Webhook 请求
 */
@Data
public class CreateWebhookRequest {

    @NotBlank(message = "name不能为空")
    @Size(max = 100, message = "name最长100字符")
    private String name;

    @NotBlank(message = "url不能为空")
    @Pattern(regexp = "^https://\\S+$", message = "url必须为 https 地址")
    @Size(max = 500, message = "url最长500字符")
    private String url;

    @Size(max = 128, message = "secret最长128字符")
    private String secret;

    @Pattern(regexp = "^\\*|[a-z_.:,-]+$", message = "events格式不合法")
    private String events;
}
