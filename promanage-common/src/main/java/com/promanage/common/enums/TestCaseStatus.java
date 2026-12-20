package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 测试用例状态枚举
 */
@Getter
@AllArgsConstructor
public enum TestCaseStatus {

    DRAFT(0, "DRAFT", "草稿"),
    READY(1, "READY", "就绪"),
    IN_PROGRESS(2, "IN_PROGRESS", "执行中"),
    PASSED(3, "PASSED", "通过"),
    FAILED(4, "FAILED", "失败"),
    BLOCKED(5, "BLOCKED", "受阻"),
    SKIPPED(6, "SKIPPED", "跳过");

    private final Integer code;

    @JsonValue
    private final String apiValue;

    private final String description;

    @JsonCreator
    public static TestCaseStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final TestCaseStatus status : values()) {
            if (status.getApiValue().equalsIgnoreCase(apiValue)) {
                return status;
            }
        }
        return null;
    }

    public static TestCaseStatus getByCode(final Integer code) {
        if (code == null) {
            return null;
        }
        for (final TestCaseStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}
