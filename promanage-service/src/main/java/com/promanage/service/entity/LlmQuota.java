package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * LLM配额实体类
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("tb_llm_quota")
@Schema(description = "Monthly LLM usage quotas per organization")
public class LlmQuota extends BaseEntity {
    private static final long serialVersionUID = 1L;

    private Long organizationId;

    private String quotaMonth;

    private Long monthlyTokenLimit;

    private Long usedTokens;

    private Integer monthlyCallLimit;

    private Integer usedCalls;

    private BigDecimal warningThreshold;

    private String status;

    private LocalDateTime lastResetAt;
}
