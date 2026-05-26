package com.promanage.service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 许可证概览响应
 */
@Data
@Builder
public class LicenseOverviewResponse {

    private Long organizationId;

    private String planType;

    private String status;

    private Integer seatsQuota;

    private Integer activeSeats;

    private Double seatUsageRatio;

    private Boolean quotaExceeded;

    private LocalDateTime validUntil;

    private LocalDateTime trialStartAt;

    private LocalDateTime trialEndAt;

    private LocalDate snapshotDate;

    private Long storageBytes;

    private Long apiCalls;
}
