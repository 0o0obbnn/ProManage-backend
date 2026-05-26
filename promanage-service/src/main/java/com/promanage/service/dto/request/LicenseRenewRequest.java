package com.promanage.service.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 续期许可证请求
 */
@Data
public class LicenseRenewRequest {

    @NotNull(message = "validUntil不能为空")
    private LocalDateTime validUntil;

    private String planType;

    @Min(value = 1, message = "seatsQuota必须大于0")
    private Integer seatsQuota;
}
