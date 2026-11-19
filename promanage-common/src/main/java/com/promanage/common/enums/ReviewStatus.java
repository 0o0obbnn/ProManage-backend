package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用例审核状态枚举
 */
@Getter
@AllArgsConstructor
public enum ReviewStatus {
    PENDING("PENDING", "待审核"),
    APPROVED("APPROVED", "已通过"),
    REJECTED("REJECTED", "已拒绝");

    @JsonValue
    private final String apiValue;
    private final String description;

    @JsonCreator
    public static ReviewStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final ReviewStatus e : values()) {
            if (e.getApiValue().equalsIgnoreCase(apiValue)) {
                return e;
            }
        }
        return null;
    }
}
