package com.promanage.service.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Aggregated digest dispatch candidate per (userId, eventType).
 */
@Data
public class NotificationDigestDispatchCandidate {

    private Long userId;

    private String eventType;

    private String digestMode;

    private Integer digestWindowMinutes;

    private Long pendingCount;

    private LocalDateTime lastCreateTime;
}
