package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * 变更请求审批状态枚举
 */
@Getter
public enum ChangeRequestApprovalStatus {

    PENDING("PENDING", "PENDING", "待审批", 0),
    APPROVED("APPROVED", "APPROVED", "已批准", 1),
    REJECTED("REJECTED", "REJECTED", "已拒绝", 2);

    private final String code;

    @JsonValue
    private final String apiValue;

    private final String description;

    private final int order;

    ChangeRequestApprovalStatus(final String code, final String apiValue, final String description, final int order) {
        this.code = code;
        this.apiValue = apiValue;
        this.description = description;
        this.order = order;
    }

    @JsonCreator
    public static ChangeRequestApprovalStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final ChangeRequestApprovalStatus status : values()) {
            if (status.getApiValue().equalsIgnoreCase(apiValue)) {
                return status;
            }
        }
        return null;
    }

    public static ChangeRequestApprovalStatus fromCode(final String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(status -> status.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
