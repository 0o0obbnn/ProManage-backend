package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 安全策略实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_security_policy")
public class SecurityPolicy extends BaseEntity {
    private static final long serialVersionUID = 1L;

    @TableField("name")
    private String name;

    @TableField("scope")
    private String scope;

    @TableField("risk_level")
    private String riskLevel;

    @TableField("enabled")
    private Boolean enabled;

    @TableField("organization_id")
    private Long organizationId;
}
