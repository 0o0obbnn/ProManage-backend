package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 事件批量写入响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "事件批量写入响应")
public class EventIngestResponse {

    @Schema(description = "接收事件总数", example = "10")
    private int received;

    @Schema(description = "成功写入事件数", example = "10")
    private long accepted;

    @Schema(description = "事件来源", example = "web")
    private String source;
}
