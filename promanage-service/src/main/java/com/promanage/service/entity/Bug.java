package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 缺陷实体（P0-2 / V2.0.16）。
 * <p>状态机：0 OPEN → 1 IN_PROGRESS → 2 RESOLVED → 3 CLOSED（可 4 REOPENED）。</p>
 *
 * @author ProManage Team
 * @since M1-08
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_bug")
@Schema(description = "缺陷")
public class Bug extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableField("project_id")
    @Schema(description = "所属项目ID")
    private Long projectId;

    @TableField("title")
    @Schema(description = "缺陷标题")
    private String title;

    @TableField("description")
    @Schema(description = "缺陷描述")
    private String description;

    @TableField("steps_to_reproduce")
    @Schema(description = "复现步骤")
    private String stepsToReproduce;

    @TableField("expected_result")
    @Schema(description = "预期结果")
    private String expectedResult;

    @TableField("actual_result")
    @Schema(description = "实际结果")
    private String actualResult;

    @TableField("severity")
    @Schema(description = "严重程度: 1低 2中 3高 4严重")
    private Integer severity;

    @TableField("priority")
    @Schema(description = "优先级: 1低 2中 3高 4紧急")
    private Integer priority;

    @TableField("status")
    @Schema(description = "状态: 0OPEN 1IN_PROGRESS 2RESOLVED 3CLOSED 4REOPENED")
    private Integer status;

    @TableField("test_case_id")
    @Schema(description = "来源用例ID")
    private Long testCaseId;

    @TableField("test_execution_id")
    @Schema(description = "来源执行ID")
    private Long testExecutionId;

    @TableField("assignee_id")
    @Schema(description = "指派人ID")
    private Long assigneeId;

    @TableField("reporter_id")
    @Schema(description = "报告人ID")
    private Long reporterId;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）")
    private Long organizationId;
}
