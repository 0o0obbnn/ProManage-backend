package com.promanage.api.dto.request;

import lombok.Data;

import java.util.Map;

/**
 * 更新通知设置请求 DTO（替代 {@code Map<String, Object>}）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 字段名与原 Map key（emailEnabled / pushEnabled / types）保持一致，前端 JSON 向后兼容。
 * </p>
 * <p>
 * {@code types} 为按通知类型的开关 Map，key 为通知类型枚举字符串
 * （SYSTEM / TASK / DOCUMENT / CHANGE / TEST / COMMENT / MENTION / APPROVAL），
 * value 为是否启用。保留为 {@code Map<String, Boolean>} 以兼容前端动态子集。
 * </p>
 */
@Data
public class NotificationSettingsRequest {

    /** 是否启用邮件通知，可空 */
    private Boolean emailEnabled;

    /** 是否启用推送通知，可空 */
    private Boolean pushEnabled;

    /** 按通知类型的开关，可空；key 为类型字符串，value 为是否启用 */
    private Map<String, Boolean> types;
}
