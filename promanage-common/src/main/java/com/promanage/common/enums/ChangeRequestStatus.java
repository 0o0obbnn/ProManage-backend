package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;
import java.util.List;

/**
 * 变更请求状态枚举
 */
@Getter
public enum ChangeRequestStatus {
    
    DRAFT("DRAFT", "DRAFT", "草稿", 0),
    SUBMITTED("SUBMITTED", "SUBMITTED", "已提交", 1),
    UNDER_REVIEW("UNDER_REVIEW", "UNDER_REVIEW", "审批中", 2),
    APPROVED("APPROVED", "APPROVED", "已批准", 3),
    REJECTED("REJECTED", "REJECTED", "已拒绝", 4),
    IMPLEMENTED("IMPLEMENTED", "IMPLEMENTED", "已实施", 5),
    CLOSED("CLOSED", "CLOSED", "已关闭", 6),
    CANCELLED("CANCELLED", "CANCELLED", "已取消", 7);
    
    private final String code;
    
    @JsonValue
    private final String apiValue;

    private final String description;
    
    private final int order;
    
    ChangeRequestStatus(final String code, final String apiValue, final String description, final int order) {
        this.code = code;
        this.apiValue = apiValue;
        this.description = description;
        this.order = order;
    }

    @JsonCreator
    public static ChangeRequestStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final ChangeRequestStatus status : values()) {
            if (status.getApiValue().equalsIgnoreCase(apiValue)) {
                return status;
            }
        }
        return null;
    }
    
    public static ChangeRequestStatus fromCode(final String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(status -> status.code.equals(code))
                .findFirst()
                .orElse(null);
    }
    
    public boolean canTransitionTo(final ChangeRequestStatus target) {
        if (target == null) {
            return false;
        }
        switch (this) {
            case DRAFT:
                return target == SUBMITTED || target == CANCELLED;
            case SUBMITTED:
                return target == UNDER_REVIEW || target == CANCELLED;
            case UNDER_REVIEW:
                return target == APPROVED || target == REJECTED || target == CANCELLED;
            case APPROVED:
                return target == IMPLEMENTED || target == CANCELLED;
            case REJECTED:
                return target == DRAFT || target == CANCELLED;
            case IMPLEMENTED:
                return target == CLOSED;
            case CLOSED:
            case CANCELLED:
                return target == DRAFT; 
            default:
                return false;
        }
    }
    
    public List<ChangeRequestStatus> getAllowedTransitions() {
        switch (this) {
            case DRAFT:
                return List.of(SUBMITTED, CANCELLED);
            case SUBMITTED:
                return List.of(UNDER_REVIEW, CANCELLED);
            case UNDER_REVIEW:
                return List.of(APPROVED, REJECTED, CANCELLED);
            case APPROVED:
                return List.of(IMPLEMENTED, CANCELLED);
            case REJECTED:
                return List.of(DRAFT, CANCELLED);
            case IMPLEMENTED:
                return List.of(CLOSED);
            case CLOSED:
            case CANCELLED:
                return List.of(DRAFT);
            default:
                return List.of();
        }
    }
    
    public boolean isFinalState() {
        return this == CLOSED || this == REJECTED || this == CANCELLED;
    }
    
    public boolean isEditable() {
        return this == DRAFT;
    }
    
    public boolean isDeletable() {
        return this == DRAFT;
    }
}
