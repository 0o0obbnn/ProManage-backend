package com.promanage.common.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.domain.ResultCode;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.EnumSet;
import java.util.Set;

/**
 * 作业状态枚举（ADR0006）
 * <p>
 * 状态机：{@code PENDING → RUNNING → SUCCEEDED | FAILED | CANCELLED}
 * </p>
 * <ul>
 *   <li>PENDING(0) —— 已提交待执行；可转移至 RUNNING / CANCELLED</li>
 *   <li>RUNNING(1) —— 执行中；可转移至 SUCCEEDED / FAILED / CANCELLED</li>
 *   <li>SUCCEEDED(2) —— 终态：执行成功</li>
 *   <li>FAILED(3) —— 终态：执行失败</li>
 *   <li>CANCELLED(4) —— 终态：已取消</li>
 * </ul>
 *
 * @author ProManage Team
 */
@Getter
@AllArgsConstructor
public enum JobStatus {

    PENDING(0, "PENDING", "待执行"),
    RUNNING(1, "RUNNING", "执行中"),
    SUCCEEDED(2, "SUCCEEDED", "成功"),
    FAILED(3, "FAILED", "失败"),
    CANCELLED(4, "CANCELLED", "已取消");

    private final Integer code;

    @JsonValue
    private final String apiValue;

    private final String description;

    /** 终态集合（不可再转移） */
    private static final Set<JobStatus> TERMINAL = EnumSet.of(SUCCEEDED, FAILED, CANCELLED);

    @JsonCreator
    public static JobStatus fromApiValue(final String apiValue) {
        if (apiValue == null) {
            return null;
        }
        for (final JobStatus status : values()) {
            if (status.getApiValue().equalsIgnoreCase(apiValue)) {
                return status;
            }
        }
        return null;
    }

    public static JobStatus getByCode(final Integer code) {
        if (code == null) {
            return null;
        }
        for (final JobStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }

    /**
     * 是否为终态（不可再转移）。
     */
    public boolean isTerminal() {
        return TERMINAL.contains(this);
    }

    /**
     * 校验状态转移是否合法；非法转移抛出 {@link BusinessException}（INVALID_STATUS）。
     *
     * @param target 目标状态
     * @throws BusinessException 当转移不合法时
     */
    public void assertTransitionTo(final JobStatus target) {
        if (!canTransitionTo(target)) {
            throw new BusinessException(ResultCode.INVALID_STATUS,
                    String.format("作业状态非法转移: %s -> %s", this.apiValue, target.apiValue));
        }
    }

    /**
     * 判断状态转移是否合法。
     * <ul>
     *   <li>终态不可再转移（目标等于自身除外，幂等）</li>
     *   <li>PENDING → RUNNING / CANCELLED</li>
     *   <li>RUNNING → SUCCEEDED / FAILED / CANCELLED</li>
     * </ul>
     */
    public boolean canTransitionTo(final JobStatus target) {
        if (this == target) {
            return true; // 幂等：同状态转移允许
        }
        return switch (this) {
            case PENDING -> target == RUNNING || target == CANCELLED;
            case RUNNING -> target == SUCCEEDED || target == FAILED || target == CANCELLED;
            // 终态不可转移
            case SUCCEEDED, FAILED, CANCELLED -> false;
        };
    }
}
