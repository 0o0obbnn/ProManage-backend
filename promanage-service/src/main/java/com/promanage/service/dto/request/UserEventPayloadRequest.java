package com.promanage.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 单条用户行为事件请求
 */
@Data
public class UserEventPayloadRequest {

    @NotBlank(message = "eventName不能为空")
    private String eventName;

    private Map<String, Object> properties;

    private LocalDateTime occurredAt;

    private Long teamId;
}
