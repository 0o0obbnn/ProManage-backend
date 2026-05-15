package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 我的变更请求响应 DTO
 * <p>
 * 用于工作台"我的变更请求"聚合视图，返回与当前用户相关的变更请求：
 * 我创建的 + 待我审批的。
 * </p>
 */
@Data
@Builder
@Schema(description = "我的变更请求响应")
public class MyChangeRequestsResponse {

    @Schema(description = "变更请求ID")
    private Long id;

    @Schema(description = "变更标题")
    private String title;

    @Schema(description = "变更状态")
    private String status;

    @Schema(description = "关联项目名称")
    private String projectName;

    @Schema(description = "创建时间")
    private String createdAt;

    @Schema(description = "更新时间")
    private String updatedAt;

    @Schema(description = "与当前用户的关系: CREATED-我创建的, PENDING_APPROVAL-待我审批的")
    private String relation;
}
