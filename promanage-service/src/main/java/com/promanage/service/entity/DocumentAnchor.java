package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文档锚点实体（P0-1 / V2.0.12）。
 * <p>文档内标题/段落锚点，用于深链定位与评论锚定。(document_id, anchor_key) 唯一。</p>
 *
 * @author ProManage Team
 * @since M1-06
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_document_anchor")
@Schema(description = "文档锚点")
public class DocumentAnchor extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableField("document_id")
    @Schema(description = "所属文档ID", example = "1")
    private Long documentId;

    @TableField("anchor_key")
    @Schema(description = "锚点键（slug）", example = "section-overview")
    private String anchorKey;

    @TableField("label")
    @Schema(description = "锚点显示文本", example = "概览")
    private String label;

    @TableField("position")
    @Schema(description = "段落序号/偏移", example = "3")
    private Integer position;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）", example = "1")
    private Long organizationId;
}
