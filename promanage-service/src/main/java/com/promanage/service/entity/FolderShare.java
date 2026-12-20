package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("tb_folder_shares")
@Schema(description = "文件夹分享记录")
public class FolderShare {

    @TableId(type = IdType.AUTO)
    @Schema(description = "分享ID")
    private Long id;

    @Schema(description = "文件夹ID")
    private Long folderId;

    @Schema(description = "分享人ID")
    private Long sharedBy;

    @Schema(description = "分享目标用户ID")
    private Long sharedWithUserId;

    @Schema(description = "外部分享令牌")
    private String shareToken;

    @Schema(description = "权限级别: READ, WRITE, ADMIN")
    private String permissionLevel;

    @Schema(description = "过期时间")
    private LocalDateTime expiresAt;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;
}
