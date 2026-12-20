package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 执行引擎类型枚举
 */
@Getter
@AllArgsConstructor
public enum EngineType {
    MANUAL("MANUAL", "人工执行"),
    API("API", "接口自动化"),
    UI("UI", "UI 自动化"),
    DATA("DATA", "测试数据生成"),
    OCR("OCR", "OCR");

    @JsonValue
    private final String apiValue;
    private final String description;

    @JsonCreator
    public static EngineType fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final EngineType e : values()) {
            if (e.getApiValue().equalsIgnoreCase(apiValue)) {
                return e;
            }
        }
        return null;
    }
}
