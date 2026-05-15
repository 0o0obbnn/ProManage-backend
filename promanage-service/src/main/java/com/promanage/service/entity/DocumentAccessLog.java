package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档访问日志实体类
 * <p>
 * 记录用户对文档的访问行为（查看、编辑、下载），
 * 用于实现"最近访问文档"功能。
 * </p>
 *
 * @author ProManage Team
 * @since 1.0.9
 */
@Data
@TableName("tb_document_access_logs")
@Schema(description = "文档访问日志")
public class DocumentAccessLog {

    /**
     * 日志ID
     */
    @TableId(type = IdType.AUTO)
    @Schema(description = "日志ID", example = "1")
    private Long id;

    /**
     * 用户ID
     */
    @Schema(description = "用户ID", example = "1")
    private Long userId;

    /**
     * 文档ID
     */
    @Schema(description = "文档ID", example = "1")
    private Long documentId;

    /**
     * 访问类型: VIEW, EDIT, DOWNLOAD
     */
    @Schema(description = "访问类型: VIEW, EDIT, DOWNLOAD", example = "VIEW")
    private String accessType;

    /**
     * 访问时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "访问时间")
    private LocalDateTime accessedAt;
}
