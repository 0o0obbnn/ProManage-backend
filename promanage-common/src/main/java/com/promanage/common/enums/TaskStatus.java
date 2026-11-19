package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 任务状态枚举
 */
@Getter
@AllArgsConstructor
public enum TaskStatus {

    TODO(0, "TODO", "待办"),
    IN_PROGRESS(1, "IN_PROGRESS", "进行中"),
    TESTING(2, "TESTING", "测试中"),
    DONE(3, "DONE", "已完成"),
    CANCELLED(4, "CANCELLED", "已取消"),
    BLOCKED(5, "BLOCKED", "受阻"),
    CLOSED(6, "CLOSED", "已关闭");

    private final Integer code;

    @JsonValue
    private final String apiValue;

    private final String description;

    @JsonCreator
    public static TaskStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final TaskStatus status : values()) {
            if (status.getApiValue().equalsIgnoreCase(apiValue)) {
                return status;
            }
        }
        return null;
    }

    public static TaskStatus getByCode(final Integer code) {
        if (code == null) {
            return null;
        }
        for (final TaskStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}
