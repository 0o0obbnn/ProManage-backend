package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * AI反馈实体类
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("tb_ai_feedback")
@Schema(description = "Feedback for AI generated content")
public class AiFeedback extends BaseEntity {
    private static final long serialVersionUID = 1L;

    private String threadId;

    private Long organizationId;

    private String jobId;

    private Long testCaseId;

    private String featureDraftId;

    private String action;

    private Long reviewerId;

    private String comment;

    private String reworkInstructions;

    private String rejectionReasons;

    private String originalDraft;

    private String revisedDraft;

    private BigDecimal confidenceScore;

    private Integer qualityRating;
}
