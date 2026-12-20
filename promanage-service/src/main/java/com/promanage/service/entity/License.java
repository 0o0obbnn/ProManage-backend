package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 组织许可证实体
 */
@Data
@TableName("tb_license")
public class License {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("organization_id")
    private Long organizationId;

    @TableField("plan_type")
    private String planType;

    @TableField("seats_quota")
    private Integer seatsQuota;

    @TableField("valid_until")
    private LocalDateTime validUntil;

    @TableField("status")
    private String status;

    @TableField("trial_start_at")
    private LocalDateTime trialStartAt;

    @TableField("trial_end_at")
    private LocalDateTime trialEndAt;

    @TableField("creator_id")
    private Long creatorId;

    @TableField("updater_id")
    private Long updaterId;

    @TableField("deleted")
    private Boolean deleted;

    @TableField("deleted_by")
    private Long deletedBy;

    @TableField("version")
    private Long version;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
