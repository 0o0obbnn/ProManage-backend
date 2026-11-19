package com.promanage.common.enums;

import java.util.Locale;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 角色状态枚举。
 * <p>
 * DB 存 int code，API 层输出 String apiValue（@JsonValue）。
 * 遵循 ProjectStatus/Severity/UserStatus 同款范式。
 * </p>
 *
 * @author ProManage Team
 * @since M2-07a 枚举统一
 */
@Getter
@AllArgsConstructor
public enum RoleStatus {
    DISABLED(0, "DISABLED", "禁用"),
    ACTIVE(1, "ACTIVE", "启用");

    private final Integer code;

    @JsonValue
    private final String apiValue;

    private final String description;

    @JsonCreator
    public static RoleStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        final String upper = apiValue.toUpperCase(Locale.ROOT);
        for (final RoleStatus status : values()) {
            if (status.apiValue.equals(upper)) {
                return status;
            }
        }
        return null;
    }

    public static RoleStatus getByCode(final Integer code) {
        if (code == null) {
            return null;
        }
        for (final RoleStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }
}
