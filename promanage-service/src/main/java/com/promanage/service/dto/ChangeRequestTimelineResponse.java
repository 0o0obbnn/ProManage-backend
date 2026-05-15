package com.promanage.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 变更请求时间线响应DTO
 * <p>
 * 包含变更请求的完整生命周期事件时间线
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-15
 */
@Data
@Builder
@Schema(description = "变更请求时间线响应")
public class ChangeRequestTimelineResponse {

    @Schema(description = "变更请求ID", example = "1")
    private Long changeRequestId;

    @Schema(description = "时间线事件列表")
    private List<TimelineEvent> events;
}
