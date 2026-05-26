package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.mapper.ChangeRequestImpactMapper;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.ChangeRequestApprovalMapper;
import com.promanage.service.IProjectService;
import com.promanage.service.service.IPermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChangeRequestServiceImpl - 集成测试")
class ChangeRequestServiceImplTest {

    @Mock
    private ChangeRequestMapper changeRequestMapper;
    @Mock
    private ChangeRequestImpactMapper changeRequestImpactMapper;
    @Mock
    private ChangeRequestApprovalMapper changeRequestApprovalMapper;
    @Mock
    private CommentMapper commentMapper;
    @Mock
    private IProjectService projectService;
    @Mock
    private IPermissionService permissionService;
    @Mock
    private ChangeRequestImpactAnalyzer changeRequestImpactAnalyzer;
    @Mock
    private ChangeRequestTimelineBuilder changeRequestTimelineBuilder;

    @InjectMocks
    private ChangeRequestServiceImpl changeRequestService;

    private static final Long CHANGE_REQUEST_ID = 1L;
    private static final Long PROJECT_ID = 10L;
    private static final Long REQUESTER_ID = 100L;

    private ChangeRequest changeRequest;

    @BeforeEach
    void setUp() {
        changeRequest = new ChangeRequest();
        changeRequest.setId(CHANGE_REQUEST_ID);
        changeRequest.setTitle("Redesign user login flow");
        changeRequest.setDescription("Update the authentication UI and API endpoints");
        changeRequest.setProjectId(PROJECT_ID);
        changeRequest.setStatus(ChangeRequestStatus.DRAFT.getCode());
        changeRequest.setRequesterId(REQUESTER_ID);
        changeRequest.setDeleted(false);
    }

    private ChangeRequestServiceImpl makeSpy() {
        ChangeRequestServiceImpl spy = spy(changeRequestService);
        doReturn(changeRequest).when(spy).getChangeRequestById(CHANGE_REQUEST_ID);
        return spy;
    }

    @Nested
    @DisplayName("validateImpactAnalysis")
    class ValidateImpactAnalysisTest {

        @Test
        @DisplayName("should update isVerified and isValid when validating")
        void shouldUpdateVerificationFields() {
            ChangeRequestImpact impact = new ChangeRequestImpact();
            impact.setId(1L);
            impact.setIsValid(true);
            impact.setIsVerified(false);
            when(changeRequestImpactMapper.selectById(1L)).thenReturn(impact);
            when(changeRequestImpactMapper.updateById(any(ChangeRequestImpact.class))).thenReturn(1);

            changeRequestService.validateImpactAnalysis(1L, false, 200L);

            verify(changeRequestImpactMapper).updateById(any(ChangeRequestImpact.class));
            assertThat(impact.getIsValid()).isFalse();
            assertThat(impact.getVerifiedBy()).isEqualTo(200L);
            assertThat(impact.getVerifiedAt()).isNotNull();
        }

        @Test
        @DisplayName("should throw when impact not found")
        void shouldThrow_whenImpactNotFound() {
            when(changeRequestImpactMapper.selectById(999L)).thenReturn(null);

            assertThatThrownBy(() -> changeRequestService.validateImpactAnalysis(999L, true, 200L))
                    .isInstanceOf(com.promanage.common.exception.BusinessException.class)
                    .hasMessageContaining("影响分析不存在");
        }
    }

    @Nested
    @DisplayName("analyzeChangeRequestImpact - force refresh")
    class ForceRefreshTest {

        @Test
        @DisplayName("should return cached results when not forcing refresh")
        void shouldReturnCached_whenNotForcingRefresh() {
            ChangeRequestServiceImpl spy = makeSpy();

            ChangeRequestImpact cached = new ChangeRequestImpact();
            cached.setId(1L);
            cached.setChangeRequestId(CHANGE_REQUEST_ID);
            cached.setEntityType("TASK");
            cached.setDeleted(false);

            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(cached));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, false);

            assertThat(impacts).hasSize(1);
            verify(changeRequestImpactAnalyzer, never()).analyze(any());
        }

        @Test
        @DisplayName("should re-analyze when forcing refresh")
        void shouldReAnalyze_whenForcingRefresh() {
            ChangeRequestServiceImpl spy = makeSpy();

            ChangeRequestImpact cached = new ChangeRequestImpact();
            cached.setId(1L);
            cached.setChangeRequestId(CHANGE_REQUEST_ID);
            cached.setEntityType("TASK");
            cached.setDeleted(false);

            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(cached));

            ChangeRequestImpact newImpact = new ChangeRequestImpact();
            newImpact.setEntityType("TASK");
            newImpact.setConfidenceScore(0.5);
            when(changeRequestImpactAnalyzer.analyze(any(ChangeRequest.class)))
                    .thenReturn(List.of(newImpact));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            verify(changeRequestImpactAnalyzer).analyze(any(ChangeRequest.class));
            verify(changeRequestImpactMapper).delete(any(LambdaQueryWrapper.class));
            verify(changeRequestImpactMapper, atLeastOnce()).insert(any(ChangeRequestImpact.class));
        }
    }
}
