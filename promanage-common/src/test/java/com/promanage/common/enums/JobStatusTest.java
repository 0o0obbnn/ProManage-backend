package com.promanage.common.enums;

import com.promanage.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JobStatus 状态机测试（M0-11）
 * <p>
 * 状态机：{@code PENDING → RUNNING → SUCCEEDED | FAILED | CANCELLED}
 * </p>
 */
class JobStatusTest {

    @Nested
    @DisplayName("合法状态转移")
    class LegalTransitionsTest {

        @ParameterizedTest
        @CsvSource({
                "PENDING, RUNNING",
                "PENDING, CANCELLED",
                "RUNNING, SUCCEEDED",
                "RUNNING, FAILED",
                "RUNNING, CANCELLED"
        })
        @DisplayName("合法转移 canTransitionTo 应返回 true 且 assertTransitionTo 不抛异常")
        void legalTransitionsShouldBeAllowed(JobStatus from, JobStatus to) {
            assertTrue(from.canTransitionTo(to),
                    from + " -> " + to + " 应为合法转移");
            assertDoesNotThrow(() -> from.assertTransitionTo(to));
        }

        @Test
        @DisplayName("同状态转移（幂等）应允许")
        void sameStatusTransitionShouldBeIdempotent() {
            for (JobStatus status : JobStatus.values()) {
                assertTrue(status.canTransitionTo(status),
                        status + " -> " + status + " 幂等转移应允许");
            }
        }
    }

    @Nested
    @DisplayName("非法状态转移")
    class IllegalTransitionsTest {

        @ParameterizedTest
        @CsvSource({
                "PENDING, SUCCEEDED",
                "PENDING, FAILED",
                "SUCCEEDED, RUNNING",
                "SUCCEEDED, FAILED",
                "FAILED, RUNNING",
                "FAILED, SUCCEEDED",
                "CANCELLED, RUNNING",
                "CANCELLED, SUCCEEDED"
        })
        @DisplayName("非法转移 canTransitionTo 应返回 false")
        void illegalTransitionsShouldBeRejected(JobStatus from, JobStatus to) {
            assertFalse(from.canTransitionTo(to),
                    from + " -> " + to + " 应为非法转移");
        }

        @ParameterizedTest
        @CsvSource({
                "PENDING, SUCCEEDED",
                "SUCCEEDED, RUNNING",
                "FAILED, PENDING",
                "CANCELLED, RUNNING"
        })
        @DisplayName("非法转移 assertTransitionTo 应抛 BusinessException")
        void illegalTransitionShouldThrow(JobStatus from, JobStatus to) {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> from.assertTransitionTo(to));
            assertEquals(1005, ex.getCode(), "应使用 INVALID_STATUS(1005) 错误码");
            assertTrue(ex.getMessage().contains(from.getApiValue()));
            assertTrue(ex.getMessage().contains(to.getApiValue()));
        }
    }

    @Nested
    @DisplayName("终态判断")
    class TerminalTest {

        @Test
        @DisplayName("SUCCEEDED/FAILED/CANCELLED 是终态")
        void terminalStatusesShouldBeTerminal() {
            assertTrue(JobStatus.SUCCEEDED.isTerminal());
            assertTrue(JobStatus.FAILED.isTerminal());
            assertTrue(JobStatus.CANCELLED.isTerminal());
        }

        @Test
        @DisplayName("PENDING/RUNNING 不是终态")
        void nonTerminalStatusesShouldNotBeTerminal() {
            assertFalse(JobStatus.PENDING.isTerminal());
            assertFalse(JobStatus.RUNNING.isTerminal());
        }
    }

    @Nested
    @DisplayName("枚举值与编码映射")
    class MappingTest {

        @Test
        @DisplayName("code 与枚举一一对应")
        void codeMappingShouldBeCorrect() {
            assertEquals(0, JobStatus.PENDING.getCode());
            assertEquals(1, JobStatus.RUNNING.getCode());
            assertEquals(2, JobStatus.SUCCEEDED.getCode());
            assertEquals(3, JobStatus.FAILED.getCode());
            assertEquals(4, JobStatus.CANCELLED.getCode());
        }

        @Test
        @DisplayName("getByCode 反查正确")
        void getByCodeShouldReverseLookup() {
            assertEquals(JobStatus.PENDING, JobStatus.getByCode(0));
            assertEquals(JobStatus.RUNNING, JobStatus.getByCode(1));
            assertEquals(JobStatus.SUCCEEDED, JobStatus.getByCode(2));
            assertEquals(JobStatus.FAILED, JobStatus.getByCode(3));
            assertEquals(JobStatus.CANCELLED, JobStatus.getByCode(4));
        }

        @Test
        @DisplayName("fromApiValue 大小写不敏感反查")
        void fromApiValueShouldBeCaseInsensitive() {
            assertEquals(JobStatus.RUNNING, JobStatus.fromApiValue("running"));
            assertEquals(JobStatus.RUNNING, JobStatus.fromApiValue("RUNNING"));
            assertEquals(JobStatus.SUCCEEDED, JobStatus.fromApiValue("Succeeded"));
        }
    }
}
