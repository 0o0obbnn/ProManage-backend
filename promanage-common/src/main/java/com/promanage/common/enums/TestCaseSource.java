package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用例来源枚举
 */
@Getter
@AllArgsConstructor
public enum TestCaseSource {
    HUMAN("HUMAN", "人工创建"),
    AI("AI", "AI Agent 生成");

    @JsonValue
    private final String apiValue;
    private final String description;

    @JsonCreator
    public static TestCaseSource fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final TestCaseSource e : values()) {
            if (e.getApiValue().equalsIgnoreCase(apiValue)) {
                return e;
            }
        }
        return null;
    }
}
