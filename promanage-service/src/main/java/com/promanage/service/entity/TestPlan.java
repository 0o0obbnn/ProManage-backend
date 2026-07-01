package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 测试计划实体（P0-2 / V2.0.15）。
 * <p>状态机：0 planning → 1 in_progress → 2 completed / 3 cancelled。</p>
 *
 * @author ProManage Team
 * @since M1-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_test_plan")
@Schema(description = "测试计划")
public class TestPlan extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableField("project_id")
    @Schema(description = "所属项目ID", example = "1")
    private Long projectId;

    @TableField("name")
    @Schema(description = "计划名称", example = "系统集成测试计划")
    private String name;

    @TableField("description")
    @Schema(description = "计划描述")
    private String description;

    @TableField("status")
    @Schema(description = "状态: 0planning 1in_progress 2completed 3cancelled", example = "0")
    private Integer status;

    @TableField("start_date")
    @Schema(description = "开始日期")
    private LocalDate startDate;

    @TableField("end_date")
    @Schema(description = "结束日期")
    private LocalDate endDate;

    @TableField("owner_id")
    @Schema(description = "负责人ID")
    private Long ownerId;

    @TableField("test_case_ids")
    @Schema(description = "关联用例ID集合(JSON)")
    private String testCaseIds;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）", example = "1")
    private Long organizationId;
}
