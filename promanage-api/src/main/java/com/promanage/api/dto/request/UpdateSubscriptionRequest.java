package com.promanage.api.dto.request;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UpdateSubscriptionRequest {
    private String plan;
    private String status;
    private Boolean autoRenew;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
}
