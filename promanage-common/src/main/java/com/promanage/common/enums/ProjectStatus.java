package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 项目状态枚举
 *
 * @author ProManage Team
 * @date 2025-09-30
 */
@Getter
@AllArgsConstructor
public enum ProjectStatus {

    PLANNING(0, "PLANNING", "计划中"),
    ACTIVE(1, "ACTIVE", "活跃"),
    COMPLETED(2, "COMPLETED", "已完成"),
    ARCHIVED(3, "ARCHIVED", "已归档"),
    SUSPENDED(4, "SUSPENDED", "已暂停");

    /**
     * 状态码 (DB)
     */
    private final Integer code;

    /**
     * API 值 (前端交互)
     */
    @JsonValue
    private final String apiValue;

    /**
     * 状态描述
     */
    private final String description;

    @JsonCreator
    public static ProjectStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final ProjectStatus status : values()) {
            if (status.getApiValue().equalsIgnoreCase(apiValue)) {
                return status;
            }
        }
        return null;
    }

    public static ProjectStatus getByCode(final Integer code) {
        if (code == null) {
            return null;
        }
        for (final ProjectStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}