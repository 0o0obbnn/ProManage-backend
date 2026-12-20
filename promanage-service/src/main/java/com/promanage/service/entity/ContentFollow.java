package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 内容关注实体类
 * <p>
 * 存储用户显式关注项目或文档的关系记录。
 * 与 Subscription（套餐/计费）完全分离。
 * </p>
 *
 * @author ProManage Team
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_content_follow")
@Schema(description = "内容关注实体")
public class ContentFollow extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 关注用户ID
     */
    @TableField("user_id")
    @Schema(description = "关注用户ID", example = "1")
    private Long userId;

    /**
     * 关注目标类型: PROJECT / DOCUMENT
     */
    @TableField("target_type")
    @Schema(description = "关注目标类型", example = "PROJECT")
    private String targetType;

    /**
     * 关注目标ID
     */
    @TableField("target_id")
    @Schema(description = "关注目标ID", example = "10")
    private Long targetId;
}
