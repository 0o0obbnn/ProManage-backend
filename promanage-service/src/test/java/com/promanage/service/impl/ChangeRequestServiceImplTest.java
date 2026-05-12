package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.ChangeRequestApprovalMapper;
import com.promanage.service.mapper.ChangeRequestImpactMapper;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.TaskMapper;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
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
    private DocumentMapper documentMapper;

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
}
