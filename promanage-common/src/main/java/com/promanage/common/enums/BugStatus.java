package com.promanage.common.enums;

import java.util.Locale;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.domain.ResultCode;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 缺陷状态机（P0-2 / M1-08）。
 * <p>合法转移：</p>
 * <pre>
 *   OPEN → IN_PROGRESS | RESOLVED | CLOSED
 *   IN_PROGRESS → RESOLVED | CLOSED
 *   RESOLVED → CLOSED | REOPENED
 *   REOPENED → IN_PROGRESS | RESOLVED | CLOSED
 *   CLOSED → REOPENED
 * </pre>
 *
 * @author ProManage Team
 * @since M1-08
 */
@Getter
@AllArgsConstructor
public enum BugStatus {
    OPEN(0, "OPEN", "新建"),
    IN_PROGRESS(1, "IN_PROGRESS", "处理中"),
    RESOLVED(2, "RESOLVED", "已解决"),
    CLOSED(3, "CLOSED", "已关闭"),
    REOPENED(4, "REOPENED", "已重开");

    private final Integer code;
    @JsonValue
    private final String apiValue;
    private final String description;

    private static final Map<Integer, BugStatus> CODE_MAP = Stream.of(values())
            .collect(Collectors.toMap(BugStatus::getCode, s -> s));
    private static final Map<String, BugStatus> API_MAP = Stream.of(values())
            .collect(Collectors.toMap(BugStatus::getApiValue, s -> s));

    /** 终态：CLOSED 不可再流转（除 REOPENED） */
    private static final Set<BugStatus> TERMINAL = EnumSet.of(CLOSED);

    @JsonCreator
    public static BugStatus fromApiValue(final String apiValue) {
        final BugStatus s = API_MAP.get(apiValue != null ? apiValue.toUpperCase(Locale.ROOT) : null);
        if (s == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "未知缺陷状态: " + apiValue);
        }
        return s;
    }

    public static BugStatus fromCode(final Integer code) {
        return CODE_MAP.get(code);
    }

    /**
     * 状态转移校验。非法转移抛 BusinessException。
     */
    public BugStatus requireTransitionTo(final BugStatus target) {
        if (!canTransitionTo(target)) {
            throw new BusinessException(ResultCode.OPERATION_FAILED,
                    String.format("非法缺陷状态转移: %s → %s", this.apiValue, target.apiValue));
        }
        return target;
    }

    public boolean canTransitionTo(final BugStatus target) {
        if (this == target) {
            return true;
        }
        return switch (this) {
            case OPEN -> EnumSet.of(IN_PROGRESS, RESOLVED, CLOSED).contains(target);
            case IN_PROGRESS -> EnumSet.of(RESOLVED, CLOSED).contains(target);
            case RESOLVED -> EnumSet.of(CLOSED, REOPENED).contains(target);
            case REOPENED -> EnumSet.of(IN_PROGRESS, RESOLVED, CLOSED).contains(target);
            case CLOSED -> target == REOPENED;
        };
    }
}
