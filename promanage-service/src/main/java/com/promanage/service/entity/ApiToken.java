package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 开放平台 API Token 实体（V2.0.33）。
 * <p>明文仅在签发响应中返回一次；库存 token_prefix（展示用前缀）+ token_hash（SHA-256 hex）。</p>
 *
 * @author ProManage Team
 * @since 2026-11-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_api_token")
@Schema(description = "开放平台 API Token")
public class ApiToken extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 状态：有效 */
    public static final int STATUS_ACTIVE = 0;
    /** 状态：已吊销 */
    public static final int STATUS_REVOKED = 1;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）")
    private Long organizationId;

    @TableField("user_id")
    @Schema(description = "签发人ID")
    private Long userId;

    @TableField("name")
    @Schema(description = "展示名")
    private String name;

    @TableField("token_prefix")
    @Schema(description = "明文前 8 位（pmp_ 前缀），列表展示用")
    private String tokenPrefix;

    @TableField("token_hash")
    @Schema(description = "SHA-256 hex，唯一")
    private String tokenHash;

    @TableField("scopes")
    @Schema(description = "权限范围，逗号分隔（read/write）")
    private String scopes;

    @TableField("status")
    @Schema(description = "状态：0 有效 1 已吊销")
    private Integer status;

    @TableField("expires_at")
    @Schema(description = "过期时间（空=不过期）")
    private LocalDateTime expiresAt;

    @TableField("last_used_at")
    @Schema(description = "最近一次使用时间")
    private LocalDateTime lastUsedAt;
}
