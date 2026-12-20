package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文档关联关系实体（P0-1 / V2.0.11）。
 * <p>源文档与其他实体（文档/任务/变更/测试用例）的关联，relation_type 区分关联性质。</p>
 *
 * @author ProManage Team
 * @since M1-06
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_document_relation")
@Schema(description = "文档关联关系")
public class DocumentRelation extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableField("source_doc_id")
    @Schema(description = "源文档ID", example = "1")
    private Long sourceDocId;

    @TableField("target_type")
    @Schema(description = "目标类型: DOCUMENT/TASK/CHANGE/TEST_CASE", example = "TASK")
    private String targetType;

    @TableField("target_id")
    @Schema(description = "目标ID", example = "2")
    private Long targetId;

    @TableField("relation_type")
    @Schema(description = "关联类型: REFERENCES/DERIVED_FROM/RELATED", example = "REFERENCES")
    private String relationType;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）", example = "1")
    private Long organizationId;
}
