package com.promanage.api.controller;

import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.dto.TaskTimeTrackingDTO;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.ITaskTimeTrackingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 工时记录越权（IDOR）归属校验回归测试。
 * <p>
 * 验证安全修复：分页查询端点显式传入他人 userId 必须被拒绝，且请求不得触达数据层。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TaskTimeTrackingController 越权(IDOR)归属校验")
class TaskTimeTrackingControllerTest {

    @Mock
    private ITaskTimeTrackingService timeTrackingService;

    @InjectMocks
    private TaskTimeTrackingController controller;

    @Test
    @DisplayName("分页查询：显式传入他人 userId 应被拒绝，且不触达数据层")
    void getTimeTrackingList_rejectsCrossUserQuery() {
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class)) {
            su.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            assertThrows(BusinessException.class, () ->
                    controller.getTimeTrackingList(null, 2L, null, null, null, null, 1, 20));
        }
        // 关键断言：越权请求在到达 service 之前即被拦截
        verifyNoInteractions(timeTrackingService);
    }

    @Test
    @DisplayName("分页查询：未指定 userId 默认查当前用户，正常放行")
    void getTimeTrackingList_defaultsToCurrentUser() {
        when(timeTrackingService.listTimeTracking(
                isNull(), eq(1L), isNull(), isNull(), isNull(), isNull(), eq(1), eq(20)))
                .thenReturn(PageResult.of(List.<TaskTimeTrackingDTO>of(), 0L, 1, 20));

        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class)) {
            su.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            assertNotNull(controller.getTimeTrackingList(null, null, null, null, null, null, 1, 20));
        }
        verify(timeTrackingService).listTimeTracking(
                isNull(), eq(1L), isNull(), isNull(), isNull(), isNull(), eq(1), eq(20));
    }

    @Test
    @DisplayName("分页查询：显式传入自己的 userId 应放行")
    void getTimeTrackingList_allowsOwnUserId() {
        when(timeTrackingService.listTimeTracking(
                isNull(), eq(1L), isNull(), isNull(), isNull(), isNull(), eq(1), eq(20)))
                .thenReturn(PageResult.of(List.<TaskTimeTrackingDTO>of(), 0L, 1, 20));

        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class)) {
            su.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            assertNotNull(controller.getTimeTrackingList(null, 1L, null, null, null, null, 1, 20));
        }
        verify(timeTrackingService).listTimeTracking(
                isNull(), eq(1L), isNull(), isNull(), isNull(), isNull(), eq(1), eq(20));
    }
}
