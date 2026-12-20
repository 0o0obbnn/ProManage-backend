package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
@Schema(description = "待处理事项响应")
public class PendingActionsResponse {

    @Schema(description = "待审批的变更请求")
    private List<PendingItem> pendingApprovals;

    @Schema(description = "分配给我的任务")
    private List<PendingItem> assignedTasks;

    @Schema(description = "未读通知")
    private List<PendingItem> unreadNotifications;

    @Data
    @Builder
    @Schema(description = "待处理事项条目")
    public static class PendingItem {

        @Schema(description = "条目ID")
        private Long id;

        @Schema(description = "条目标题")
        private String title;

        @Schema(description = "条目类型")
        private String type;

        @Schema(description = "关联项目ID")
        private Long projectId;

        @Schema(description = "创建时间")
        private String createdAt;
    }
}
