package com.promanage.common.enums;

import com.promanage.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * BugStatus 状态机测试（M1-08 / C2 修复）。
 * <p>覆盖合法转移（通过）+ 非法转移（抛 BusinessException）+ 自反转移。</p>
 */
@DisplayName("BugStatus 状态机")
class BugStatusTest {

    @ParameterizedTest(name = "{0} → {1} 合法")
    @CsvSource({
            "OPEN, IN_PROGRESS",
            "OPEN, RESOLVED",
            "OPEN, CLOSED",
            "IN_PROGRESS, RESOLVED",
            "IN_PROGRESS, CLOSED",
            "RESOLVED, CLOSED",
            "RESOLVED, REOPENED",
            "REOPENED, IN_PROGRESS",
            "REOPENED, RESOLVED",
            "REOPENED, CLOSED",
            "CLOSED, REOPENED"
    })
    @DisplayName("合法转移 requireTransitionTo 不抛异常")
    void legalTransitions(BugStatus from, BugStatus to) {
        assertThat(from.canTransitionTo(to)).isTrue();
        assertDoesNotThrow(() -> from.requireTransitionTo(to));
    }

    @ParameterizedTest(name = "{0} → {1} 非法")
    @CsvSource({
            "CLOSED, IN_PROGRESS",
            "CLOSED, RESOLVED",
            "CLOSED, OPEN",
            "OPEN, REOPENED",
            "IN_PROGRESS, OPEN",
            "IN_PROGRESS, REOPENED",
            "RESOLVED, IN_PROGRESS",
            "RESOLVED, OPEN"
    })
    @DisplayName("非法转移 requireTransitionTo 抛 BusinessException")
    void illegalTransitions(BugStatus from, BugStatus to) {
        assertThat(from.canTransitionTo(to)).isFalse();
        assertThatThrownBy(() -> from.requireTransitionTo(to))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("非法缺陷状态转移");
    }

    @Test
    @DisplayName("相同状态自反转移合法")
    void selfTransition() {
        for (BugStatus s : BugStatus.values()) {
            assertThat(s.canTransitionTo(s)).as("%s → %s", s, s).isTrue();
            assertDoesNotThrow(() -> s.requireTransitionTo(s));
        }
    }

    @Test
    @DisplayName("fromApiValue/fromCode 双向解析")
    void apiAndCodeRoundTrip() {
        assertThat(BugStatus.fromApiValue("OPEN")).isEqualTo(BugStatus.OPEN);
        assertThat(BugStatus.fromApiValue("in_progress")).isEqualTo(BugStatus.IN_PROGRESS);
        assertThat(BugStatus.fromCode(0)).isEqualTo(BugStatus.OPEN);
        assertThat(BugStatus.fromCode(4)).isEqualTo(BugStatus.REOPENED);
    }
}
