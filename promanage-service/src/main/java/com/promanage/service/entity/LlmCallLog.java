package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * LLM调用日志实体类
 */
@Data
@Accessors(chain = true)
@TableName("tb_llm_call_log")
@Schema(description = "Log of LLM API calls")
public class LlmCallLog implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String threadId;

    private Long organizationId;

    private String jobId;

    private String nodeName;

    private String provider;

    private String model;

    private String promptHash;

    private Integer promptTokens;

    private Integer completionTokens;

    private Integer totalTokens;

    private BigDecimal costUsd;

    private Integer latencyMs;

    private String status;

    private Boolean cacheHit;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
