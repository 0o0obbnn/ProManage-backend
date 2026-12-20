package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "工作台仪表盘响应")
public class WorkspaceDashboardResponse {

    @Schema(description = "待办任务数")
    private int pendingTaskCount;

    @Schema(description = "未读通知数")
    private int unreadNotificationCount;

    @Schema(description = "待审批变更请求数")
    private int pendingApprovalCount;

    @Schema(description = "订阅项目数")
    private int subscribedProjectCount;

    @Schema(description = "我的文档总数")
    private int myDocumentCount;
}
