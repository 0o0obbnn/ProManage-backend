package com.promanage.dto;

import lombok.Data;

/**
 * 创建外部分享链接请求 DTO
 * <p>
 * 用于 {@code FolderShareController.createExternalShare} 接口，
 * 替代原来的 {@code Map<String, Object>}。
 * </p>
 */
@Data
public class CreateExternalShareRequest {

    /** 权限级别，缺省时由 Controller 回退为 "READ" */
    private String permissionLevel;

    /** 过期时间（字符串形式，由 Service 层解析） */
    private String expiresAt;
}
