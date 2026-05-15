package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestApproval;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.Comment;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Task;
import com.promanage.service.dto.ChangeRequestTimelineResponse;
import com.promanage.service.dto.TimelineEvent;
import com.promanage.service.mapper.ChangeRequestApprovalMapper;
import com.promanage.service.mapper.ChangeRequestImpactMapper;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.mapper.TaskDependencyMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.TestCaseMapper;
import com.promanage.service.IProjectService;
import com.promanage.service.service.IPermissionService;
import com.promanage.service.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChangeRequestServiceImpl - 变更请求影响分析测试")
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
    private TaskMapper taskMapper;

    @Mock
    private TestCaseMapper testCaseMapper;

    @Mock
    private TaskDependencyMapper taskDependencyMapper;

    @Mock
    private DocumentTagMapper documentTagMapper;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private IUserService userService;

    @InjectMocks
    private ChangeRequestServiceImpl changeRequestService;

    private static final Long CHANGE_REQUEST_ID = 1L;
    private static final Long PROJECT_ID = 10L;
    private static final Long REQUESTER_ID = 100L;

    private ChangeRequest changeRequest;
    private Task task1;
    private Task task2;
    private Document doc1;
    private Document doc2;

    @BeforeEach
    void setUp() {
        // Configure mappers to return empty list by default (lenient to avoid unnecessary stubbing)
        lenient().when(testCaseMapper.selectList(any())).thenReturn(Collections.emptyList());
        lenient().when(taskDependencyMapper.selectList(any())).thenReturn(Collections.emptyList());
        lenient().when(documentTagMapper.selectList(any())).thenReturn(Collections.emptyList());

        // Given: a valid change request belonging to project 10
        changeRequest = new ChangeRequest();
        changeRequest.setId(CHANGE_REQUEST_ID);
        changeRequest.setTitle("Redesign user login flow");
        changeRequest.setDescription("Update the authentication UI and API endpoints");
        changeRequest.setProjectId(PROJECT_ID);
        changeRequest.setStatus(ChangeRequestStatus.DRAFT.getCode());
        changeRequest.setRequesterId(REQUESTER_ID);
        changeRequest.setDeleted(false);

        // Given: tasks belonging to the same project
        task1 = new Task();
        task1.setId(201L);
        task1.setTitle("Implement OAuth2 integration");
        task1.setProjectId(PROJECT_ID);
        task1.setStatus(0);
        task1.setDeleted(false);

        task2 = new Task();
        task2.setId(202L);
        task2.setTitle("Update session management");
        task2.setProjectId(PROJECT_ID);
        task2.setStatus(1);
        task2.setDeleted(false);

        // Given: documents belonging to the same project
        doc1 = new Document();
        doc1.setId(301L);
        doc1.setTitle("Authentication API Specification");
        doc1.setProjectId(PROJECT_ID);
        doc1.setStatus(2);
        doc1.setDeleted(false);

        doc2 = new Document();
        doc2.setId(302L);
        doc2.setTitle("Login UI Design Document");
        doc2.setProjectId(PROJECT_ID);
        doc2.setStatus(0);
        doc2.setDeleted(false);
    }

    // =========================================================================
    // Helper: configure mocks for the public analyzeChangeRequestImpact method
    // =========================================================================

    private void setUpImpactAnalysisBasics() {
        // The public method calls getChangeRequestById which calls
        // changeRequestMapper.selectById internally (after a permission check).
        // Since the class uses SecurityUtils.getCurrentUserId() which will throw
        // in a unit-test context, we must test through a path that does not
        // require security. The private getChangeRequestByIdWithoutPermissionCheck
        // is only used by internal methods, and analyzeChangeRequestImpact calls
        // the *public* getChangeRequestById which hits SecurityUtils.
        //
        // To work around this, we spy on the service and suppress the permission
        // check. Alternatively, we can mock the mapper and let the service call
        // the permission-checking version -- but SecurityUtils is a static call.
        //
        // The simplest approach: use a spy and stub getChangeRequestById to
        // return our fixture, bypassing the SecurityUtils call.
    }

    // =========================================================================
    // Nested: analyzeChangeRequestImpact
    // =========================================================================

    @Nested
    @DisplayName("analyzeChangeRequestImpact")
    class AnalyzeChangeRequestImpactTest {

        @Test
        @DisplayName("should return real impacts based on actual project tasks and documents")
        void shouldReturnRealImpacts_whenAnalyzingChangeRequest() {
            // Given: spy to bypass SecurityUtils permission check
            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(changeRequest).when(spy).getChangeRequestById(CHANGE_REQUEST_ID);

            // And: no cached impacts exist
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            // And: project has tasks and documents
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            // When
            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            // Then: impacts should reference actual entity titles, not hardcoded strings
            List<String> entityTitles = impacts.stream()
                    .map(ChangeRequestImpact::getEntityTitle)
                    .toList();

            assertThat(entityTitles)
                    .as("Impact titles must come from real project data, not hardcoded values")
                    .doesNotContain("项目文档", "项目任务");

            // And: titles should match actual task/document titles
            assertThat(entityTitles)
                    .contains("Implement OAuth2 integration", "Update session management",
                            "Authentication API Specification", "Login UI Design Document");

            // And: each impact is persisted
            verify(changeRequestImpactMapper, atLeastOnce()).insert(any(ChangeRequestImpact.class));
        }

        @Test
        @DisplayName("should include task impacts when project has tasks")
        void shouldIncludeTaskImpacts_whenProjectHasTasks() {
            // Given
            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(changeRequest).when(spy).getChangeRequestById(CHANGE_REQUEST_ID);
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            // When
            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            // Then: all impacts should be of TASK type
            List<ChangeRequestImpact> taskImpacts = impacts.stream()
                    .filter(i -> "TASK".equals(i.getEntityType()))
                    .toList();

            assertThat(taskImpacts)
                    .as("Should include impact entries for each task in the project")
                    .hasSize(2);

            assertThat(taskImpacts)
                    .extracting(ChangeRequestImpact::getEntityTitle)
                    .containsExactlyInAnyOrder("Implement OAuth2 integration", "Update session management");
        }

        @Test
        @DisplayName("should include document impacts when project has documents")
        void shouldIncludeDocumentImpacts_whenProjectHasDocuments() {
            // Given
            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(changeRequest).when(spy).getChangeRequestById(CHANGE_REQUEST_ID);
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            // When
            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            // Then: all impacts should be of DOCUMENT type
            List<ChangeRequestImpact> docImpacts = impacts.stream()
                    .filter(i -> "DOCUMENT".equals(i.getEntityType()))
                    .toList();

            assertThat(docImpacts)
                    .as("Should include impact entries for each document in the project")
                    .hasSize(2);

            assertThat(docImpacts)
                    .extracting(ChangeRequestImpact::getEntityTitle)
                    .containsExactlyInAnyOrder("Authentication API Specification", "Login UI Design Document");
        }

        @Test
        @DisplayName("should return empty impacts when project has no tasks or documents")
        void shouldReturnEmptyImpacts_whenProjectHasNoTasksOrDocuments() {
            // Given
            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(changeRequest).when(spy).getChangeRequestById(CHANGE_REQUEST_ID);
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            // When
            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            // Then
            assertThat(impacts)
                    .as("Should return empty list when no tasks or documents exist")
                    .isEmpty();

            // And: nothing should be inserted
            verify(changeRequestImpactMapper, never()).insert(any(ChangeRequestImpact.class));
        }

        @Test
        @DisplayName("should set correct entity IDs matching real task and document IDs")
        void shouldSetCorrectEntityIds_whenCreatingImpacts() {
            // Given
            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(changeRequest).when(spy).getChangeRequestById(CHANGE_REQUEST_ID);
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            // When
            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            // Then: impact entity IDs must match the real task/document IDs
            List<Long> taskEntityIds = impacts.stream()
                    .filter(i -> "TASK".equals(i.getEntityType()))
                    .map(ChangeRequestImpact::getEntityId)
                    .toList();

            List<Long> docEntityIds = impacts.stream()
                    .filter(i -> "DOCUMENT".equals(i.getEntityType()))
                    .map(ChangeRequestImpact::getEntityId)
                    .toList();

            assertThat(taskEntityIds)
                    .as("Task impact entityIds must match actual task IDs")
                    .containsExactlyInAnyOrder(201L, 202L);

            assertThat(docEntityIds)
                    .as("Document impact entityIds must match actual document IDs")
                    .containsExactlyInAnyOrder(301L, 302L);

            // And: every impact must have a non-null entityId
            assertThat(impacts)
                    .allMatch(i -> i.getEntityId() != null,
                            "Every impact entry must reference a real entity ID");
        }
    }

    // =========================================================================
    // Nested: getTimeline
    // =========================================================================

    @Nested
    @DisplayName("getTimeline")
    class GetTimelineTest {

        private static final Long USER_ID = 200L;

        @Test
        @DisplayName("should throw when changeRequestId is null")
        void shouldThrow_whenChangeRequestIdIsNull() {
            assertThatThrownBy(() -> changeRequestService.getTimeline(null, USER_ID))
                    .isInstanceOf(com.promanage.common.exception.BusinessException.class)
                    .hasMessageContaining("变更请求ID不能为空");
        }

        @Test
        @DisplayName("should throw when user has no view permission")
        void shouldThrow_whenNoViewPermission() {
            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(false).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);

            assertThatThrownBy(() -> spy.getTimeline(CHANGE_REQUEST_ID, USER_ID))
                    .isInstanceOf(com.promanage.common.exception.BusinessException.class)
                    .hasMessageContaining("没有权限");
        }

        @Test
        @DisplayName("should return CREATED event from createTime")
        void shouldReturnCreatedEvent() {
            LocalDateTime now = LocalDateTime.now();
            changeRequest.setCreateTime(now);
            changeRequest.setCreatorId(REQUESTER_ID);

            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(true).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);
            when(changeRequestMapper.selectById(CHANGE_REQUEST_ID)).thenReturn(changeRequest);
            when(changeRequestApprovalMapper.findByChangeRequestId(CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = spy.getTimeline(CHANGE_REQUEST_ID, USER_ID);

            assertThat(response.getChangeRequestId()).isEqualTo(CHANGE_REQUEST_ID);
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
            changeRequest.setCreatorId(REQUESTER_ID);
            changeRequest.setRequesterId(REQUESTER_ID);

            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(true).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);
            when(changeRequestMapper.selectById(CHANGE_REQUEST_ID)).thenReturn(changeRequest);
            when(changeRequestApprovalMapper.findByChangeRequestId(CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = spy.getTimeline(CHANGE_REQUEST_ID, USER_ID);

            List<String> types = response.getEvents().stream()
                    .map(TimelineEvent::getEventType).toList();
            assertThat(types).contains("SUBMITTED");
        }

        @Test
        @DisplayName("should include approval events from approval records")
        void shouldIncludeApprovalEvents() {
            LocalDateTime created = LocalDateTime.now().minusDays(3);
            changeRequest.setCreateTime(created);
            changeRequest.setCreatorId(REQUESTER_ID);

            ChangeRequestApproval approval = new ChangeRequestApproval();
            approval.setId(500L);
            approval.setApproverId(300L);
            approval.setApproverName("审批人张三");
            approval.setStatus("APPROVED");
            approval.setComments("同意变更");
            approval.setApprovedAt(LocalDateTime.now().minusDays(1));
            approval.setCreateTime(LocalDateTime.now().minusDays(2));

            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(true).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);
            when(changeRequestMapper.selectById(CHANGE_REQUEST_ID)).thenReturn(changeRequest);
            when(changeRequestApprovalMapper.findByChangeRequestId(CHANGE_REQUEST_ID))
                    .thenReturn(List.of(approval));
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = spy.getTimeline(CHANGE_REQUEST_ID, USER_ID);

            List<TimelineEvent> approvalEvents = response.getEvents().stream()
                    .filter(e -> "APPROVED".equals(e.getEventType()) || "REJECTED".equals(e.getEventType()))
                    .toList();
            assertThat(approvalEvents).hasSize(1);
            assertThat(approvalEvents.get(0).getActorName()).isEqualTo("审批人张三");
            assertThat(approvalEvents.get(0).getMetadata()).containsEntry("comments", "同意变更");
        }

        @Test
        @DisplayName("should include IMPLEMENTED event when implementedAt is set")
        void shouldIncludeImplementedEvent() {
            changeRequest.setCreateTime(LocalDateTime.now().minusDays(3));
            setField(changeRequest, "implementedAt", LocalDateTime.now().minusHours(2));
            changeRequest.setCreatorId(REQUESTER_ID);
            changeRequest.setAssigneeId(REQUESTER_ID);

            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(true).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);
            when(changeRequestMapper.selectById(CHANGE_REQUEST_ID)).thenReturn(changeRequest);
            when(changeRequestApprovalMapper.findByChangeRequestId(CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = spy.getTimeline(CHANGE_REQUEST_ID, USER_ID);

            List<String> types = response.getEvents().stream()
                    .map(TimelineEvent::getEventType).toList();
            assertThat(types).contains("IMPLEMENTED");
        }

        @Test
        @DisplayName("should include COMMENT_ADDED events from comments")
        void shouldIncludeCommentEvents() {
            changeRequest.setCreateTime(LocalDateTime.now().minusDays(1));
            changeRequest.setCreatorId(REQUESTER_ID);

            Comment comment = new Comment();
            comment.setId(600L);
            comment.setAuthorId(USER_ID);
            comment.setContent("这是一个评论");
            comment.setCreateTime(LocalDateTime.now());

            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(true).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);
            when(changeRequestMapper.selectById(CHANGE_REQUEST_ID)).thenReturn(changeRequest);
            when(changeRequestApprovalMapper.findByChangeRequestId(CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CHANGE_REQUEST_ID))
                    .thenReturn(List.of(comment));

            ChangeRequestTimelineResponse response = spy.getTimeline(CHANGE_REQUEST_ID, USER_ID);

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
            changeRequest.setCreatorId(REQUESTER_ID);

            ChangeRequestImpact impact = new ChangeRequestImpact();
            impact.setId(700L);
            impact.setEntityType("TASK");
            impact.setEntityTitle("Implement OAuth2 integration");
            impact.setImpactLevel("HIGH");
            impact.setConfidenceScore(0.85);
            impact.setCreatorId(REQUESTER_ID);
            impact.setCreateTime(LocalDateTime.now());
            impact.setDeleted(false);

            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(true).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);
            when(changeRequestMapper.selectById(CHANGE_REQUEST_ID)).thenReturn(changeRequest);
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(impact));
            when(changeRequestApprovalMapper.findByChangeRequestId(CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = spy.getTimeline(CHANGE_REQUEST_ID, USER_ID);

            List<TimelineEvent> impactEvents = response.getEvents().stream()
                    .filter(e -> "IMPACT_ANALYSIS".equals(e.getEventType()))
                    .toList();
            assertThat(impactEvents).hasSize(1);
            assertThat(impactEvents.get(0).getMetadata()).containsEntry("entityType", "TASK");
            assertThat(impactEvents.get(0).getMetadata()).containsEntry("impactLevel", "HIGH");
        }

        @Test
        @DisplayName("should sort all events by timestamp ascending")
        void shouldSortEventsByTimestamp() {
            LocalDateTime day1 = LocalDateTime.of(2025, 10, 1, 10, 0);
            LocalDateTime day2 = LocalDateTime.of(2025, 10, 2, 10, 0);
            LocalDateTime day3 = LocalDateTime.of(2025, 10, 3, 10, 0);

            changeRequest.setCreateTime(day1);
            setField(changeRequest, "submittedAt", day2);
            setField(changeRequest, "implementedAt", day3);
            changeRequest.setCreatorId(REQUESTER_ID);
            changeRequest.setRequesterId(REQUESTER_ID);
            changeRequest.setAssigneeId(REQUESTER_ID);

            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(true).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);
            when(changeRequestMapper.selectById(CHANGE_REQUEST_ID)).thenReturn(changeRequest);
            when(changeRequestApprovalMapper.findByChangeRequestId(CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = spy.getTimeline(CHANGE_REQUEST_ID, USER_ID);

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
            changeRequest.setCreatorId(REQUESTER_ID);
            changeRequest.setRequesterId(REQUESTER_ID);
            changeRequest.setUpdaterId(USER_ID);

            ChangeRequestServiceImpl spy = spy(changeRequestService);
            doReturn(true).when(spy).hasChangeRequestViewPermission(CHANGE_REQUEST_ID, USER_ID);
            when(changeRequestMapper.selectById(CHANGE_REQUEST_ID)).thenReturn(changeRequest);
            when(changeRequestApprovalMapper.findByChangeRequestId(CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());
            when(commentMapper.findByEntityTypeAndEntityId("CHANGE_REQUEST", CHANGE_REQUEST_ID))
                    .thenReturn(Collections.emptyList());

            ChangeRequestTimelineResponse response = spy.getTimeline(CHANGE_REQUEST_ID, USER_ID);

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
