package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 严重程度枚举
 * <p>
 * 适用于 Bug, TestCase 等。
 * 注意：DB code 4 同时表示 CRITICAL/BLOCKER，getByCode(4)=CRITICAL（读回为 CRITICAL）。
 * </p>
 */
@Getter
@AllArgsConstructor
public enum Severity {

    TRIVIAL(1, "TRIVIAL", "琐碎"),
    MINOR(2, "MINOR", "次要"),
    MAJOR(3, "MAJOR", "严重"),
    CRITICAL(4, "CRITICAL", "关键"),
    BLOCKER(4, "BLOCKER", "阻塞");

    private final Integer code;

    @JsonValue
    private final String apiValue;

    private final String description;

    @JsonCreator
    public static Severity fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final Severity severity : values()) {
            if (severity.getApiValue().equalsIgnoreCase(apiValue)) {
                return severity;
            }
        }
        return null;
    }

    public static Severity getByCode(final Integer code) {
        if (code == null) {
            return null;
        }
        for (final Severity severity : values()) {
            if (severity.getCode().equals(code)) {
                return severity;
            }
        }
        return null;
    }

    public int getValue() {
        return code;
    }
}
