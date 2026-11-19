package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 出站 Webhook 实体（开放平台 / V2.0.33）。
 *
 * @author ProManage Team
 * @since 2026-11-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_webhook")
@Schema(description = "出站 Webhook 配置")
public class Webhook extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 状态：启用 */
    public static final int STATUS_ENABLED = 0;
    /** 状态：停用 */
    public static final int STATUS_DISABLED = 1;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）")
    private Long organizationId;

    @TableField("name")
    @Schema(description = "展示名")
    private String name;

    @TableField("url")
    @Schema(description = "回调地址")
    private String url;

    @TableField("secret")
    @Schema(description = "HMAC-SHA256 签名密钥（可空=不签名）")
    private String secret;

    @TableField("events")
    @Schema(description = "订阅事件类型，逗号分隔（'*'=全部）")
    private String events;

    @TableField("status")
    @Schema(description = "状态：0 启用 1 停用")
    private Integer status;

    @TableField("last_delivery_at")
    @Schema(description = "最近一次投递时间")
    private LocalDateTime lastDeliveryAt;

    @TableField("last_delivery_ok")
    @Schema(description = "最近一次投递是否成功")
    private Boolean lastDeliveryOk;
}
