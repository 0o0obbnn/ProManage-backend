package com.promanage.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 创建 API Token 请求
 */
@Data
public class CreateApiTokenRequest {

    @NotBlank(message = "name不能为空")
    @Size(max = 100, message = "name最长100字符")
    private String name;

    @Pattern(regexp = "^(read|write)(,read|,write)*$", message = "scopes只允许 read/write 组合")
    private String scopes;

    /** 过期时间，空=不过期 */
    private LocalDateTime expiresAt;
}
