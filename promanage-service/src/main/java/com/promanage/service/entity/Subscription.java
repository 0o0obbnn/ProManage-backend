package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 订阅实体类
 * <p>
 * 存储用户订阅信息，包括套餐、状态、自动续费等
 * </p>
 *
 * @author ProManage Team
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_subscription")
@Schema(description = "订阅实体")
public class Subscription extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 用户ID
     */
    @TableField("user_id")
    @Schema(description = "用户ID", example = "1")
    private Long userId;

    /**
     * 套餐类型
     */
    @TableField("plan")
    @Schema(description = "套餐类型 (FREE/PRO/ENTERPRISE)", example = "PRO")
    private String plan;

    /**
     * 订阅状态
     */
    @TableField("status")
    @Schema(description = "订阅状态 (ACTIVE/EXPIRED/CANCELLED)", example = "ACTIVE")
    private String status;

    /**
     * 是否自动续费
     */
    @TableField("auto_renew")
    @Schema(description = "是否自动续费", example = "true")
    private Boolean autoRenew;

    /**
     * 开始时间
     */
    @TableField("start_at")
    @Schema(description = "订阅开始时间")
    private LocalDateTime startAt;

    /**
     * 结束时间
     */
    @TableField("end_at")
    @Schema(description = "订阅结束时间")
    private LocalDateTime endAt;
}
