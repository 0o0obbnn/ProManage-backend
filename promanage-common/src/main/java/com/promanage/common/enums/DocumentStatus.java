package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文档状态枚举
 */
@Getter
@AllArgsConstructor
public enum DocumentStatus {

    DRAFT(0, "DRAFT", "草稿"),
    UNDER_REVIEW(1, "UNDER_REVIEW", "审批中"),
    PUBLISHED(2, "PUBLISHED", "已发布"),
    ARCHIVED(3, "ARCHIVED", "已归档"),
    APPROVED(4, "APPROVED", "已批准"),
    DEPRECATED(5, "DEPRECATED", "已废弃");

    private final Integer code;

    @JsonValue
    private final String apiValue;

    private final String description;

    @JsonCreator
    public static DocumentStatus fromApiValue(String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (DocumentStatus status : values()) {
            if (status.getApiValue().equalsIgnoreCase(apiValue)) {
                return status;
            }
        }
        return null;
    }

    public static DocumentStatus getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (DocumentStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }

    public static Integer toCode(String statusStr) {
        if (statusStr == null) {
            return null;
        }
        for (DocumentStatus ds : values()) {
            if (ds.name().equalsIgnoreCase(statusStr) || ds.getDescription().equalsIgnoreCase(statusStr) || ds.getApiValue().equalsIgnoreCase(statusStr)) {
                return ds.getCode();
            }
        }
        return null;
    }
}