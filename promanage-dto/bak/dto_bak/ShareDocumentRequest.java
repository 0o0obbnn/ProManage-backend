package com.promanage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 分享文档请求DTO
 * <p>
 * 该端点目前以"回显"语义工作：合法的分享参数会被原样组织到响应的 {@code share} 字段中，
 * 以便前端在真正落库前先完成参数校验与预览。所有字段均可选，缺省时回退为空集合/空值。
 * </p>
 *
 * @author ProManage Team
 */
@Data
@Schema(description = "分享文档请求")
public class ShareDocumentRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 分享目标用户ID列表
     */
    @Schema(description = "分享目标用户ID列表", example = "[2,3]")
    private List<Long> userIds;

    /**
     * 分享权限/角色 (例如 view/edit)
     */
    @Schema(description = "分享权限/角色", example = "view")
    private String permission;

    /**
     * 分享有效期 (小时)
     */
    @Schema(description = "分享有效期 (小时)", example = "72")
    private Integer expiresInHours;

    /**
     * 附带给被分享者的留言
     */
    @Schema(description = "附带留言", example = "请协助审阅该文档")
    private String message;
}
