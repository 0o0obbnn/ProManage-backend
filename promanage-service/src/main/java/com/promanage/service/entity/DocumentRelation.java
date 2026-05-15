package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档关联关系实体类
 * <p>
 * 文档之间的显式关联关系（引用、依赖、相关等）
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-12
 */
@Data
@TableName("tb_document_relation")
@Schema(description = "文档关联关系")
public class DocumentRelation {

    /**
     * 关联关系ID
     */
    @TableId(type = IdType.AUTO)
    @Schema(description = "关联关系ID", example = "1")
    private Long id;

    /**
     * 源文档ID
     */
    @Schema(description = "源文档ID", example = "1")
    private Long sourceDocumentId;

    /**
     * 目标文档ID
     */
    @Schema(description = "目标文档ID", example = "2")
    private Long targetDocumentId;

    /**
     * 关联类型
     * REFERENCES - 引用
     * DEPENDS_ON - 依赖
     * RELATED_TO - 相关
     */
    @Schema(description = "关联类型", example = "REFERENCES",
            allowableValues = {"REFERENCES", "DEPENDS_ON", "RELATED_TO"})
    private String relationType;

    /**
     * 关系描述
     */
    @Schema(description = "关系描述", example = "参考测试用例文档")
    private String description;

    /**
     * 创建人ID
     */
    @Schema(description = "创建人ID", example = "1")
    private Long creatorId;

    /**
     * 逻辑删除标志
     */
    @Schema(description = "逻辑删除标志", example = "false")
    private Boolean deleted;

    /**
     * 删除人ID
     */
    @Schema(description = "删除人ID")
    private Long deletedBy;

    /**
     * 创建时间
     */
    @Schema(description = "创建时间", example = "2025-10-12T10:00:00")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @Schema(description = "更新时间", example = "2025-10-12T10:00:00")
    private LocalDateTime updateTime;
}
