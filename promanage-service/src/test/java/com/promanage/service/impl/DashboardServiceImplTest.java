package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.mapper.*;
import com.promanage.service.IUserService;
import com.promanage.service.entity.*;
import com.promanage.common.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock
    private TaskMapper taskMapper;
    @Mock
    private ChangeRequestMapper changeRequestMapper;
    @Mock
    private ProjectMapper projectMapper;
    @Mock
    private ProjectMemberMapper projectMemberMapper;
    @Mock
    private TestCaseMapper testCaseMapper;
    @Mock
    private AuditLogMapper auditLogMapper;
    @Mock
    private UserEventMapper userEventMapper;
    @Mock
    private IUserService userService;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    @Test
    void getDevTaskFlow_shouldReturnMetrics() {
        when(taskMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());
        when(changeRequestMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());

        Map<String, Object> result = dashboardService.getDevTaskFlow(1L);

        assertNotNull(result);
        assertTrue(result.containsKey("myTasks"));
        assertTrue(result.containsKey("prQueue"));
        assertTrue(result.containsKey("bugList"));
    }

    @Test
    void getPmFeedbackAggregate_shouldReturnFeedback() {
        when(userEventMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());
        when(changeRequestMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());

        Map<String, Object> result = dashboardService.getPmFeedbackAggregate(1L);

        assertNotNull(result);
        assertTrue(result.containsKey("prdDrafts"));
    }

    @Test
    void getExecPortfolio_shouldReturnPortfolio() {
        when(projectMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());
        when(projectMemberMapper.findByUserId(1L)).thenReturn(new ArrayList<>());
        when(changeRequestMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());

        Map<String, Object> result = dashboardService.getExecPortfolio(1L);

        assertNotNull(result);
        assertTrue(result.containsKey("pulse"));
        assertTrue(result.containsKey("portfolios"));
    }

    @Test
    void getQaLab_shouldReturnQaStats() {
        when(testCaseMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());
        when(projectMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(new ArrayList<>());

        Map<String, Object> result = dashboardService.getQaLab(1L);

        assertNotNull(result);
        assertTrue(result.containsKey("testMatrix"));
        assertTrue(result.containsKey("releaseGate"));
    }
}
