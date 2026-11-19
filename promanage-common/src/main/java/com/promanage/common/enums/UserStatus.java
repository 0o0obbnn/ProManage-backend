package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户状态枚举
 *
 * @author ProManage Team
 * @date 2025-09-30
 */
@Getter
@AllArgsConstructor
public enum UserStatus {

    /**
     * 禁用
     */
    DISABLED(0, "DISABLED", "禁用"),

    /**
     * 正常
     */
    ACTIVE(1, "ACTIVE", "正常"),

    /**
     * 锁定
     */
    LOCKED(2, "LOCKED", "锁定");

    /**
     * 状态码
     */
    private final Integer code;

    @JsonValue
    private final String apiValue;

    /**
     * 状态描述
     */
    private final String description;

    @JsonCreator
    public static UserStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final UserStatus status : values()) {
            if (status.getApiValue().equalsIgnoreCase(apiValue)) {
                return status;
            }
        }
        return null;
    }

    /**
     * 根据code获取枚举
     *
     * @param code 状态码
     * @return UserStatus
     */
    public static UserStatus getByCode(final Integer code) {
        if (code == null) {
            return null;
        }
        for (final UserStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}
