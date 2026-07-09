package com.promanage.dto;

import lombok.Data;

import java.util.Map;

/**
 * 更新通知设置请求 DTO
 * <p>
 * 用于 {@code NotificationController.updateNotificationSettings} 接口，
 * 替代原来的 {@code Map<String, Object>} payload（整个 payload 被合并进用户偏好）。
 * 现仅 {@link #preferences} 作为合并目标，避免任意键值对透传。
 * </p>
 */
@Data
public class UpdateNotificationSettingsRequest {

    /** 待合并的通知设置，可为空 */
    private Map<String, Object> preferences;
}
