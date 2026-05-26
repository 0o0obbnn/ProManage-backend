package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 组织用量快照实体
 */
@Data
@TableName("tb_usage_snapshot")
public class UsageSnapshot {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("organization_id")
    private Long organizationId;

    @TableField("snapshot_date")
    private LocalDate snapshotDate;

    @TableField("active_seats")
    private Integer activeSeats;

    @TableField("storage_bytes")
    private Long storageBytes;

    @TableField("api_calls")
    private Long apiCalls;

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
