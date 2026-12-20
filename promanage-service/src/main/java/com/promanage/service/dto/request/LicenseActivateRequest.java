package com.promanage.service.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 激活许可证请求
 */
@Data
public class LicenseActivateRequest {

    @NotBlank(message = "planType不能为空")
    private String planType;

    @NotNull(message = "seatsQuota不能为空")
    @Min(value = 1, message = "seatsQuota必须大于0")
    private Integer seatsQuota;

    @NotNull(message = "validUntil不能为空")
    private LocalDateTime validUntil;
}
