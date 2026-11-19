package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI线程元数据实体类
 */
@Data
@Accessors(chain = true)
@TableName("tb_ai_thread_metadata")
@Schema(description = "Metadata for AI threads")
public class AiThreadMetadata implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId
    private String threadId;

    private String jobId;

    private String status;

    private Integer revisionCount;

    private Integer tokensUsed;

    private Integer latencyMs;

    private String modelUsed;

    private Long organizationId;

    private LocalDateTime expiresAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
