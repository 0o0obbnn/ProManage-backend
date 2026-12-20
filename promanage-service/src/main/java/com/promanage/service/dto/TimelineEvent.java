package com.promanage.service.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 变更请求时间线事件DTO
 * <p>
 * 表示变更请求生命周期中的单个事件
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-15
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "变更请求时间线事件")
public class TimelineEvent {

    @Schema(description = "事件ID", example = "1")
    private Long id;

    @Schema(description = "事件时间")
    private LocalDateTime timestamp;

    @Schema(description = "事件类型", example = "APPROVED")
    private String eventType;

    @Schema(description = "操作人ID", example = "1")
    private Long actorId;

    @Schema(description = "操作人姓名", example = "张三")
    private String actorName;

    @Schema(description = "事件描述", example = "审批通过")
    private String description;

    @Schema(description = "额外元数据")
    private Map<String, Object> metadata;
}
