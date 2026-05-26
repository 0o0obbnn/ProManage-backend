package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户行为埋点事件实体
 */
@Data
@TableName("tb_user_event")
public class UserEvent {

    @TableId(value = "event_id", type = IdType.AUTO)
    private Long eventId;

    @TableField("organization_id")
    private Long organizationId;

    @TableField("team_id")
    private Long teamId;

    @TableField("user_id")
    private Long userId;

    @TableField("event_name")
    private String eventName;

    @TableField("properties_json")
    private String propertiesJson;

    @TableField("source")
    private String source;

    @TableField("occurred_at")
    private LocalDateTime occurredAt;

    @TableField("received_at")
    private LocalDateTime receivedAt;
}
