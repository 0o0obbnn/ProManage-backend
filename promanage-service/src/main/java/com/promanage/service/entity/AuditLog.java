package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作审计日志实体
 */
@Data
@TableName("tb_audit_log")
public class AuditLog {

    @TableId(value = "audit_id", type = IdType.AUTO)
    private Long auditId;

    @TableField("organization_id")
    private Long organizationId;

    @TableField("actor_id")
    private Long actorId;

    @TableField("actor_type")
    private String actorType;

    @TableField("action")
    private String action;

    @TableField("resource_type")
    private String resourceType;

    @TableField("resource_id")
    private String resourceId;

    @TableField("ip_address")
    private String ipAddress;

    @TableField("user_agent")
    private String userAgent;

    @TableField("payload_hash")
    private String payloadHash;

    @TableField("before_payload")
    private String beforePayload;

    @TableField("after_payload")
    private String afterPayload;

    @TableField("result")
    private String result;

    @TableField("error_code")
    private String errorCode;

    @TableField("occurred_at")
    private LocalDateTime occurredAt;
}
