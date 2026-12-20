package com.promanage.service.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 批量用户行为事件请求
 */
@Data
public class UserEventBatchRequest {

    @NotEmpty(message = "events不能为空")
    @Valid
    private List<UserEventPayloadRequest> events;

    /**
     * 事件来源：web/mobile/api
     */
    private String source;
}
