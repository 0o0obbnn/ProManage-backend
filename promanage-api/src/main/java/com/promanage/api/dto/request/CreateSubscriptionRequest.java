package com.promanage.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CreateSubscriptionRequest {
    @NotBlank
    private String plan;
    private String status;
    private Boolean autoRenew;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
}
