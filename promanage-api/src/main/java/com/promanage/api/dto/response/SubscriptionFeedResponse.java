package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 订阅内容动态响应 DTO
 * <p>
 * 用于工作台"订阅动态"接口，返回当前用户订阅的项目/文档的最近活动。
 * </p>
 */
@Data
@Builder
@Schema(description = "订阅内容动态响应")
public class SubscriptionFeedResponse {

    @Schema(description = "活动ID")
    private Long id;

    @Schema(description = "活动类型")
    private String activityType;

    @Schema(description = "活动内容描述")
    private String content;

    @Schema(description = "目标名称（项目名/文档名）")
    private String targetName;

    @Schema(description = "操作者姓名")
    private String actorName;

    @Schema(description = "活动时间")
    private String createdAt;
}
