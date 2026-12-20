package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 优先级枚举
 */
@Getter
@AllArgsConstructor
public enum Priority {
    
    LOW(1, "LOW", "低", "#52c41a"),
    MEDIUM(2, "MEDIUM", "中", "#1890ff"),
    HIGH(3, "HIGH", "高", "#faad14"),
    URGENT(4, "URGENT", "紧急", "#f5222d");
    
    private final Integer code;
    
    @JsonValue
    private final String apiValue;
    
    private final String description;
    
    private final String color;
    
    @JsonCreator
    public static Priority fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final Priority priority : values()) {
            if (priority.getApiValue().equalsIgnoreCase(apiValue)) {
                return priority;
            }
        }
        return null;
    }
    
    public static Priority getByCode(final Integer code) {
        if (code == null) {
            return MEDIUM; // Maintain previous default behavior
        }
        for (final Priority priority : values()) {
            if (priority.getCode().equals(code)) {
                return priority;
            }
        }
        return MEDIUM;
    }

    // Previous codebase calls fromValue and gets 'value'
    public static Priority fromValue(final Integer value) {
        return getByCode(value);
    }
    
    public int getValue() {
        return code;
    }

    public boolean isHighOrUrgent() {
        return this == HIGH || this == URGENT;
    }
}
