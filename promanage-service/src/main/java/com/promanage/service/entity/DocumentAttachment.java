package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文档附件实体类
 * <p>
 * 存储文档关联的附件文件信息
 * </p>
 *
 * @author ProManage Team
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_document_attachment")
@Schema(description = "文档附件实体")
public class DocumentAttachment extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 文档ID
     */
    @TableField("document_id")
    @Schema(description = "文档ID", example = "1")
    private Long documentId;

    /**
     * 文件名
     */
    @TableField("file_name")
    @Schema(description = "文件名", example = "设计文档.pdf")
    private String fileName;

    /**
     * 文件路径/URL
     */
    @TableField("file_path")
    @Schema(description = "文件路径/URL", example = "/uploads/design_doc.pdf")
    private String filePath;

    /**
     * 文件大小（字节）
     */
    @TableField("file_size")
    @Schema(description = "文件大小（字节）", example = "204800")
    private Long fileSize;

    /**
     * 文件MIME类型
     */
    @TableField("mime_type")
    @Schema(description = "文件MIME类型", example = "application/pdf")
    private String mimeType;

    /**
     * 上传人ID
     */
    @TableField("uploader_id")
    @Schema(description = "上传人ID", example = "1")
    private Long uploaderId;
}
