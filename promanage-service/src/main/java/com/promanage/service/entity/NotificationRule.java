package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * Notification rule configuration entity.
 * Controls which event types generate notifications for each user and through which channel.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("tb_notification_rules")
public class NotificationRule {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("event_type")
    private String eventType;

    @TableField("channel")
    private String channel;

    @TableField("enabled")
    private Boolean enabled;

    @TableField("digest_mode")
    private String digestMode;

    @TableField("digest_window_minutes")
    private Integer digestWindowMinutes;

    @TableField("webhook_url")
    private String webhookUrl;

    @TableField("slack_webhook_url")
    private String slackWebhookUrl;

    @TableField("teams_webhook_url")
    private String teamsWebhookUrl;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
