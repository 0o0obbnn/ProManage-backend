package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档锚点实体类
 * <p>
 * 存储文档内标题锚点，用于深链接定位
 * </p>
 *
 * @author ProManage Team
 * @since 1.0.13
 */
@Data
@TableName("tb_document_anchor")
@Schema(description = "文档锚点")
public class DocumentAnchor {

    @TableId(type = IdType.AUTO)
    @Schema(description = "锚点ID")
    private Long id;

    @Schema(description = "所属文档ID")
    private Long documentId;

    @Schema(description = "锚点键（slug形式）")
    private String anchorKey;

    @Schema(description = "锚点类型: HEADING, PARAGRAPH")
    private String anchorType;

    @Schema(description = "原始标题文本")
    private String sourceText;

    @Schema(description = "近似行号")
    private Integer lineNumber;

    @Schema(description = "创建人ID")
    private Long creatorId;

    @Schema(description = "更新人ID")
    private Long updaterId;

    @Schema(description = "逻辑删除标志")
    private Boolean deleted;

    @Schema(description = "删除人ID")
    private Long deletedBy;

    @Schema(description = "乐观锁版本号")
    private Long version;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
