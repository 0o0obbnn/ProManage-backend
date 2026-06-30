package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 异步作业实体（ADR0006）
 * <p>
 * 作业状态机：{@code PENDING → RUNNING → SUCCEEDED | FAILED | CANCELLED}。
 * 不继承 {@code BaseEntity}：作业为基础设施表，无逻辑删除/乐观锁/审计人字段。
 * </p>
 *
 * @author ProManage Team
 */
@Data
@Accessors(chain = true)
@TableName("tb_job")
public class Job implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 对外作业ID（UUID）
     */
    @TableField("job_id")
    private String jobId;

    /**
     * 作业类型
     */
    @TableField("type")
    private String type;

    /**
     * 状态：0PENDING 1RUNNING 2SUCCEEDED 3FAILED 4CANCELLED
     */
    @TableField("status")
    private Integer status;

    /**
     * JSON 入参
     */
    @TableField("payload")
    private String payload;

    /**
     * 进度 0~1
     */
    @TableField("progress")
    private BigDecimal progress;

    /**
     * 结果引用（MinIO key 或 JSON）
     */
    @TableField("result_ref")
    private String resultRef;

    /**
     * 错误信息
     */
    @TableField("error")
    private String error;

    /**
     * 幂等键（ADR0004）
     */
    @TableField("idempotency_key")
    private String idempotencyKey;

    /**
     * 回调URL
     */
    @TableField("callback_url")
    private String callbackUrl;

    /**
     * 提交人ID
     */
    @TableField("submitter_id")
    private Long submitterId;

    /**
     * 租户ID（组织）
     */
    @TableField("organization_id")
    private Long organizationId;

    /**
     * 创建时间
     */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    /**
     * 开始执行时间
     */
    @TableField("started_at")
    private LocalDateTime startedAt;

    /**
     * 完成时间
     */
    @TableField("finished_at")
    private LocalDateTime finishedAt;
}
