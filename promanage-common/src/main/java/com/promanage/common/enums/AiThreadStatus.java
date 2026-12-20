package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 线程业务状态枚举
 */
@Getter
@AllArgsConstructor
public enum AiThreadStatus {
    RUNNING("RUNNING", "执行中"),
    PENDING_REVIEW("PENDING_REVIEW", "等待人审"),
    COMPLETED("COMPLETED", "已完成"),
    FAILED("FAILED", "失败"),
    CANCELLED("CANCELLED", "已取消");

    @JsonValue
    private final String apiValue;
    private final String description;

    @JsonCreator
    public static AiThreadStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final AiThreadStatus e : values()) {
            if (e.getApiValue().equalsIgnoreCase(apiValue)) {
                return e;
            }
        }
        return null;
    }
}
