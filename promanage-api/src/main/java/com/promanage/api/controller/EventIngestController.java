package com.promanage.api.controller;

import com.promanage.api.dto.response.EventIngestResponse;
import com.promanage.common.audit.Auditable;
import com.promanage.common.domain.Result;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.request.UserEventBatchRequest;
import com.promanage.service.IUserEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 事件采集控制器
 */
@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
@Tag(name = "事件采集", description = "用户行为埋点入口")
public class EventIngestController {

    private final IUserEventService userEventService;

    @PostMapping("/batch")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量写入用户事件")
    @Auditable(action = "INGEST_EVENT", resourceType = "UserEvent")
    public Result<EventIngestResponse> ingestBatch(@Valid @RequestBody final UserEventBatchRequest request) {
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));

        final long accepted = userEventService.ingestBatch(request, currentUserId);
        final EventIngestResponse response = EventIngestResponse.builder()
                .received(request.getEvents().size())
                .accepted(accepted)
                .source(request.getSource())
                .build();
        return Result.success(response);
    }
}
