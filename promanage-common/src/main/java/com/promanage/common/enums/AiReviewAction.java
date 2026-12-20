package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 人审决策枚举
 */
@Getter
@AllArgsConstructor
public enum AiReviewAction {
    APPROVE("approve", "通过"),
    REJECT("reject", "拒绝"),
    REWORK("rework", "返工");

    @JsonValue
    private final String apiValue;
    private final String description;

    @JsonCreator
    public static AiReviewAction fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final AiReviewAction e : values()) {
            if (e.getApiValue().equalsIgnoreCase(apiValue)) {
                return e;
            }
        }
        return null;
    }
}
