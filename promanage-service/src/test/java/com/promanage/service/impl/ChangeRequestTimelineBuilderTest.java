package com.promanage.service.impl;

import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestApproval;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.Comment;
import com.promanage.service.dto.ChangeRequestTimelineResponse;
import com.promanage.service.dto.TimelineEvent;
import com.promanage.service.mapper.ChangeRequestApprovalMapper;
import com.promanage.service.mapper.ChangeRequestImpactMapper;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.service.IUserService;
import com.promanage.common.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChangeRequestTimelineBuilder - 时间线构建测试")
class ChangeRequestTimelineBuilderTest {

    @Mock
    private ChangeRequestApprovalMapper changeRequestApprovalMapper;
    @Mock
    private ChangeRequestImpactMapper changeRequestImpactMapper;
    @Mock
    private CommentMapper commentMapper;
    @Mock
    private IUserService userService;

    @InjectMocks
    private ChangeRequestTimelineBuilder builder;

    private static final Long CR_ID = 1L;
    private static final Long REQUESTER_ID = 100L;
    private static final Long USER_ID = 200L;

    private ChangeRequest changeRequest;

    @BeforeEach
    void setUp() {
        changeRequest = new ChangeRequest();
        changeRequest.setId(CR_ID);
        changeRequest.setTitle("Test CR");
        changeRequest.setProjectId(10L);
        changeRequest.setStatus(ChangeRequestStatus.DRAFT.getCode());
        changeRequest.setRequesterId(REQUESTER_ID);
        changeRequest.setCreatorId(REQUESTER_ID);
        changeRequest.setDeleted(false);

        User mockUser = new User();
        mockUser.setId(REQUESTER_ID);
        mockUser.setRealName("测试用户");
        when(userService.getById(REQUESTER_ID)).thenReturn(mockUser);
    }

    @Nested
    @DisplayName("buildTimeline - basic events")
    class BasicEventsTest {

        @Test
        @DisplayName("should return CREATED event from createTime")
        void shouldReturnCreatedEvent() {
            LocalDateTime now = LocalDateTime.now();
            changeRequest.setCreateTime(now);

            when(changeRequestApprovalMapper.findByChangeRequestId(CR_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CR_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = builder.buildTimeline(changeRequest);

            assertThat(response.getChangeRequestId()).isEqualTo(CR_ID);
            assertThat(response.getEvents()).hasSize(1);
            assertThat(response.getEvents().get(0).getEventType()).isEqualTo("CREATED");
            assertThat(response.getEvents().get(0).getTimestamp()).isEqualTo(now);
        }

        @Test
        @DisplayName("should return SUBMITTED event when submittedAt is set")
        void shouldReturnSubmittedEvent() {
            LocalDateTime created = LocalDateTime.now().minusDays(2);
            LocalDateTime submitted = LocalDateTime.now().minusDays(1);
            changeRequest.setCreateTime(created);
            setField(changeRequest, "submittedAt", submitted);
            changeRequest.setRequesterId(REQUESTER_ID);

            when(changeRequestApprovalMapper.findByChangeRequestId(CR_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CR_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = builder.buildTimeline(changeRequest);

            List<String> types = response.getEvents().stream()
                    .map(TimelineEvent::getEventType).toList();
            assertThat(types).contains("SUBMITTED");
        }

        @Test
        @DisplayName("should include IMPLEMENTED event when implementedAt is set")
        void shouldIncludeImplementedEvent() {
            changeRequest.setCreateTime(LocalDateTime.now().minusDays(3));
            setField(changeRequest, "implementedAt", LocalDateTime.now().minusHours(2));
            changeRequest.setAssigneeId(REQUESTER_ID);

            when(changeRequestApprovalMapper.findByChangeRequestId(CR_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CR_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = builder.buildTimeline(changeRequest);

            List<String> types = response.getEvents().stream()
                    .map(TimelineEvent::getEventType).toList();
            assertThat(types).contains("IMPLEMENTED");
        }
    }

    @Nested
    @DisplayName("buildTimeline - approval events")
    class ApprovalEventsTest {

        @Test
        @DisplayName("should include approval events from approval records")
        void shouldIncludeApprovalEvents() {
            changeRequest.setCreateTime(LocalDateTime.now().minusDays(3));

            ChangeRequestApproval approval = new ChangeRequestApproval();
            approval.setId(500L);
            approval.setApproverId(USER_ID);
            approval.setApproverName("审批人张三");
            approval.setStatus("APPROVED");
            approval.setComments("同意变更");
            approval.setApprovedAt(LocalDateTime.now().minusDays(1));
            approval.setCreateTime(LocalDateTime.now().minusDays(2));

            when(changeRequestApprovalMapper.findByChangeRequestId(CR_ID))
                    .thenReturn(List.of(approval));
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CR_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = builder.buildTimeline(changeRequest);

            List<TimelineEvent> approvalEvents = response.getEvents().stream()
                    .filter(e -> "APPROVED".equals(e.getEventType()) || "REJECTED".equals(e.getEventType()))
                    .toList();
            assertThat(approvalEvents).hasSize(1);
            assertThat(approvalEvents.get(0).getActorName()).isEqualTo("审批人张三");
            assertThat(approvalEvents.get(0).getMetadata()).containsEntry("comments", "同意变更");
        }
    }

    @Nested
    @DisplayName("buildTimeline - comment and impact events")
    class CommentAndImpactEventsTest {

        @Test
        @DisplayName("should include COMMENT_ADDED events from comments")
        void shouldIncludeCommentEvents() {
            changeRequest.setCreateTime(LocalDateTime.now().minusDays(1));

            Comment comment = new Comment();
            comment.setId(600L);
            comment.setAuthorId(REQUESTER_ID);
            comment.setContent("这是一个评论");
            comment.setCreateTime(LocalDateTime.now());

            when(changeRequestApprovalMapper.findByChangeRequestId(CR_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CR_ID))
                    .thenReturn(List.of(comment));

            ChangeRequestTimelineResponse response = builder.buildTimeline(changeRequest);

            List<TimelineEvent> commentEvents = response.getEvents().stream()
                    .filter(e -> "COMMENT_ADDED".equals(e.getEventType()))
                    .toList();
            assertThat(commentEvents).hasSize(1);
            assertThat(commentEvents.get(0).getMetadata()).containsKey("contentPreview");
        }

        @Test
        @DisplayName("should include IMPACT_ANALYSIS events from impact records")
        void shouldIncludeImpactAnalysisEvents() {
            changeRequest.setCreateTime(LocalDateTime.now().minusDays(1));

            ChangeRequestImpact impact = new ChangeRequestImpact();
            impact.setId(700L);
            impact.setEntityType("TASK");
            impact.setEntityTitle("Implement OAuth2 integration");
            impact.setImpactLevel("HIGH");
            impact.setConfidenceScore(0.85);
            impact.setCreatorId(REQUESTER_ID);
            impact.setCreateTime(LocalDateTime.now());
            impact.setDeleted(false);

            when(changeRequestImpactMapper.selectList(any()))
                    .thenReturn(List.of(impact));
            when(changeRequestApprovalMapper.findByChangeRequestId(CR_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CR_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = builder.buildTimeline(changeRequest);

            List<TimelineEvent> impactEvents = response.getEvents().stream()
                    .filter(e -> "IMPACT_ANALYSIS".equals(e.getEventType()))
                    .toList();
            assertThat(impactEvents).hasSize(1);
            assertThat(impactEvents.get(0).getMetadata()).containsEntry("entityType", "TASK");
            assertThat(impactEvents.get(0).getMetadata()).containsEntry("impactLevel", "HIGH");
        }
    }

    @Nested
    @DisplayName("buildTimeline - sorting and special events")
    class SortingAndSpecialEventsTest {

        @Test
        @DisplayName("should sort all events by timestamp ascending")
        void shouldSortEventsByTimestamp() {
            LocalDateTime day1 = LocalDateTime.of(2025, 10, 1, 10, 0);
            LocalDateTime day2 = LocalDateTime.of(2025, 10, 2, 10, 0);
            LocalDateTime day3 = LocalDateTime.of(2025, 10, 3, 10, 0);

            changeRequest.setCreateTime(day1);
            setField(changeRequest, "submittedAt", day2);
            setField(changeRequest, "implementedAt", day3);
            changeRequest.setRequesterId(REQUESTER_ID);
            changeRequest.setAssigneeId(REQUESTER_ID);

            when(changeRequestApprovalMapper.findByChangeRequestId(CR_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CR_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = builder.buildTimeline(changeRequest);

            List<LocalDateTime> timestamps = response.getEvents().stream()
                    .map(TimelineEvent::getTimestamp).toList();
            assertThat(timestamps).isSorted();
        }

        @Test
        @DisplayName("should include REOPENED event when CR is DRAFT with prior closedAt")
        void shouldIncludeReopenedEvent() {
            LocalDateTime created = LocalDateTime.now().minusDays(5);
            LocalDateTime submitted = LocalDateTime.now().minusDays(4);
            LocalDateTime closed = LocalDateTime.now().minusDays(2);
            LocalDateTime updated = LocalDateTime.now().minusDays(1);

            changeRequest.setCreateTime(created);
            setField(changeRequest, "submittedAt", submitted);
            setField(changeRequest, "closedAt", closed);
            changeRequest.setUpdateTime(updated);
            changeRequest.setStatus("DRAFT");
            changeRequest.setUpdaterId(USER_ID);

            when(changeRequestApprovalMapper.findByChangeRequestId(CR_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CR_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = builder.buildTimeline(changeRequest);

            List<String> types = response.getEvents().stream()
                    .map(TimelineEvent::getEventType).toList();
            assertThat(types).contains("REOPENED");
        }
    }

    private static void setField(Object target, String fieldName, Object value) {
        try {
            var field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException("Failed to set field: " + fieldName, e);
        }
    }
}
