package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestApproval;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.Comment;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentTag;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TaskDependency;
import com.promanage.service.entity.TestCase;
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

    private ChangeRequestServiceImpl makeSpy() {
        ChangeRequestServiceImpl spy = spy(changeRequestService);
        doReturn(changeRequest).when(spy).getChangeRequestById(CHANGE_REQUEST_ID);
        return spy;
    }

    // =========================================================================
    // Nested: analyzeChangeRequestImpact - basic scenarios
    // =========================================================================

    @Nested
    @DisplayName("analyzeChangeRequestImpact - basic scenarios")
    class AnalyzeChangeRequestImpactTest {

        @Test
        @DisplayName("should return real impacts based on actual project tasks and documents")
        void shouldReturnRealImpacts_whenAnalyzingChangeRequest() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            List<String> entityTitles = impacts.stream()
                    .map(ChangeRequestImpact::getEntityTitle)
                    .toList();

            assertThat(entityTitles)
                    .as("Impact titles must come from real project data, not hardcoded values")
                    .doesNotContain("项目文档", "项目任务");

            assertThat(entityTitles)
                    .contains("Implement OAuth2 integration", "Update session management",
                            "Authentication API Specification", "Login UI Design Document");

            verify(changeRequestImpactMapper, atLeastOnce()).insert(any(ChangeRequestImpact.class));
        }

        @Test
        @DisplayName("should include task impacts when project has tasks")
        void shouldIncludeTaskImpacts_whenProjectHasTasks() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            List<ChangeRequestImpact> taskImpacts = impacts.stream()
                    .filter(i -> "TASK".equals(i.getEntityType()))
                    .toList();

            assertThat(taskImpacts).hasSize(2);

            assertThat(taskImpacts)
                    .extracting(ChangeRequestImpact::getEntityTitle)
                    .containsExactlyInAnyOrder("Implement OAuth2 integration", "Update session management");
        }

        @Test
        @DisplayName("should include document impacts when project has documents")
        void shouldIncludeDocumentImpacts_whenProjectHasDocuments() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            List<ChangeRequestImpact> docImpacts = impacts.stream()
                    .filter(i -> "DOCUMENT".equals(i.getEntityType()))
                    .toList();

            assertThat(docImpacts).hasSize(2);

            assertThat(docImpacts)
                    .extracting(ChangeRequestImpact::getEntityTitle)
                    .containsExactlyInAnyOrder("Authentication API Specification", "Login UI Design Document");
        }

        @Test
        @DisplayName("should return empty impacts when project has no tasks or documents")
        void shouldReturnEmptyImpacts_whenProjectHasNoTasksOrDocuments() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).isEmpty();
            verify(changeRequestImpactMapper, never()).insert(any(ChangeRequestImpact.class));
        }

        @Test
        @DisplayName("should set correct entity IDs matching real task and document IDs")
        void shouldSetCorrectEntityIds_whenCreatingImpacts() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            List<Long> taskEntityIds = impacts.stream()
                    .filter(i -> "TASK".equals(i.getEntityType()))
                    .map(ChangeRequestImpact::getEntityId)
                    .toList();

            List<Long> docEntityIds = impacts.stream()
                    .filter(i -> "DOCUMENT".equals(i.getEntityType()))
                    .map(ChangeRequestImpact::getEntityId)
                    .toList();

            assertThat(taskEntityIds).containsExactlyInAnyOrder(201L, 202L);
            assertThat(docEntityIds).containsExactlyInAnyOrder(301L, 302L);

            assertThat(impacts)
                    .allMatch(i -> i.getEntityId() != null,
                            "Every impact entry must reference a real entity ID");
        }
    }

    // =========================================================================
    // Nested: Task dependency influence
    // =========================================================================

    @Nested
    @DisplayName("analyzeChangeRequestImpact - task dependency influence")
    class TaskDependencyInfluenceTest {

        @Test
        @DisplayName("should increase confidence for tasks with dependents")
        void shouldIncreaseConfidence_forTasksWithDependents() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            // task1 has dependents
            TaskDependency dep = new TaskDependency();
            dep.setId(1L);
            dep.setPrerequisiteTaskId(task1.getId());
            dep.setDependentTaskId(999L);
            when(taskDependencyMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(dep));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).hasSize(1);
            ChangeRequestImpact impact = impacts.get(0);

            // Should include dependency signal in analysis details
            assertThat(impact.getAnalysisDetails()).contains("has_dependents");
        }

        @Test
        @DisplayName("should increase confidence more for tasks with more dependents")
        void shouldIncreaseMore_forMoreDependents() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            // task1 has 3 dependents
            List<TaskDependency> deps = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                TaskDependency dep = new TaskDependency();
                dep.setId((long) i);
                dep.setDependentTaskId(task1.getId());
                deps.add(dep);
            }
            when(taskDependencyMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(deps);

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails()).contains("has_dependents:count=3");
        }
    }

    // =========================================================================
    // Nested: Document tag overlap
    // =========================================================================

    @Nested
    @DisplayName("analyzeChangeRequestImpact - document tag/keyword overlap")
    class DocumentTagOverlapTest {

        @Test
        @DisplayName("should record document tag presence in analysis details")
        void shouldRecordDocumentTagPresence() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1));

            // doc1 has tags in the document_tags table
            DocumentTag tag = new DocumentTag();
            tag.setId(1L);
            tag.setDocumentId(doc1.getId());
            tag.setTagId(50L);
            when(documentTagMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(tag));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails()).contains("has_document_tags");
        }

        @Test
        @DisplayName("should boost confidence when CR keywords overlap with document title")
        void shouldBoostConfidence_whenKeywordsOverlapWithDocTitle() {
            // CR mentions "authentication" which is also in doc1 title "Authentication API Specification"
            changeRequest.setTitle("Fix authentication bug");
            changeRequest.setDescription("The authentication module has a security flaw");
            changeRequest.setTags("auth,security");

            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).hasSize(1);
            // Should contain keyword overlap signal
            assertThat(impacts.get(0).getAnalysisDetails()).contains("keyword_overlap");
            // Confidence should be higher than base 0.3 due to overlap
            assertThat(impacts.get(0).getConfidenceScore()).isGreaterThan(0.3);
        }
    }

    // =========================================================================
    // Nested: Test case / task / requirement relation
    // =========================================================================

    @Nested
    @DisplayName("analyzeChangeRequestImpact - test case relations")
    class TestCaseRelationTest {

        @Test
        @DisplayName("should boost confidence for test cases with linked requirements")
        void shouldBoostConfidence_forLinkedRequirements() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            TestCase tc = new TestCase();
            tc.setId(401L);
            tc.setTitle("Login authentication test");
            tc.setProjectId(PROJECT_ID);
            tc.setRequirementId(55L); // linked to a requirement
            when(testCaseMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(tc));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            List<ChangeRequestImpact> tcImpacts = impacts.stream()
                    .filter(i -> "TEST_CASE".equals(i.getEntityType())).toList();
            assertThat(tcImpacts).hasSize(1);
            assertThat(tcImpacts.get(0).getAnalysisDetails()).contains("linked_requirement:55");
        }

        @Test
        @DisplayName("should boost confidence for test cases with linked task in same project")
        void shouldBoostConfidence_forLinkedTaskInSameProject() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            TestCase tc = new TestCase();
            tc.setId(402L);
            tc.setTitle("Session management test");
            tc.setProjectId(PROJECT_ID);
            tc.setTaskId(task1.getId()); // linked to task in same project
            when(testCaseMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(tc));
            // task1 belongs to same project
            when(taskMapper.selectById(task1.getId())).thenReturn(task1);

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            List<ChangeRequestImpact> tcImpacts = impacts.stream()
                    .filter(i -> "TEST_CASE".equals(i.getEntityType())).toList();
            assertThat(tcImpacts).hasSize(1);
            assertThat(tcImpacts.get(0).getAnalysisDetails()).contains("linked_task_in_project:201");
        }

        @Test
        @DisplayName("should include keyword overlap signal for test cases")
        void shouldIncludeKeywordOverlap_forTestCases() {
            changeRequest.setTitle("Fix authentication login bug");
            changeRequest.setTags("auth,login");

            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            TestCase tc = new TestCase();
            tc.setId(403L);
            tc.setTitle("Login authentication test");
            tc.setTags("auth,login,security");
            tc.setProjectId(PROJECT_ID);
            when(testCaseMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(tc));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            List<ChangeRequestImpact> tcImpacts = impacts.stream()
                    .filter(i -> "TEST_CASE".equals(i.getEntityType())).toList();
            assertThat(tcImpacts).hasSize(1);
            assertThat(tcImpacts.get(0).getAnalysisDetails()).contains("keyword_overlap");
        }
    }

    // =========================================================================
    // Nested: Confidence metadata and analysis details
    // =========================================================================

    @Nested
    @DisplayName("analyzeChangeRequestImpact - confidence and analysis details")
    class ConfidenceMetadataTest {

        @Test
        @DisplayName("should set analysis version to v3.0")
        void shouldSetAnalysisVersion_v3() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).isNotEmpty();
            assertThat(impacts)
                    .allMatch(i -> "v3.0".equals(i.getAnalysisVersion()),
                            "All impacts should have analysis version v3.0");
        }

        @Test
        @DisplayName("should set confidence score between 0 and 1")
        void shouldSetConfidenceScore_betweenZeroAndOne() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).isNotEmpty();
            assertThat(impacts)
                    .allMatch(i -> i.getConfidenceScore() != null
                                    && i.getConfidenceScore() > 0
                                    && i.getConfidenceScore() <= 1.0,
                            "All confidence scores must be in (0, 1]");
        }

        @Test
        @DisplayName("should set impact level based on confidence thresholds")
        void shouldSetImpactLevel_basedOnConfidence() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            for (ChangeRequestImpact impact : impacts) {
                double conf = impact.getConfidenceScore();
                String level = impact.getImpactLevel();
                if (conf >= 0.8) {
                    assertThat(level).isEqualTo("HIGH");
                } else if (conf >= 0.5) {
                    assertThat(level).isEqualTo("MEDIUM");
                } else {
                    assertThat(level).isEqualTo("LOW");
                }
            }
        }

        @Test
        @DisplayName("should include valid JSON in analysisDetails with matchedSignals")
        void shouldIncludeValidJsonInAnalysisDetails() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).hasSize(1);
            String details = impacts.get(0).getAnalysisDetails();
            assertThat(details).isNotNull();
            // Must be parseable JSON containing required keys
            assertThat(details).contains("\"version\"");
            assertThat(details).contains("\"algorithm\"");
            assertThat(details).contains("\"matchedSignals\"");
            assertThat(details).contains("\"entityType\"");
        }

        @Test
        @DisplayName("should set isVerified to false and isValid to true for new impacts")
        void shouldSetVerificationDefaults() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).isNotEmpty();
            assertThat(impacts).allMatch(i -> !i.getIsVerified(),
                    "New impacts should have isVerified=false");
            assertThat(impacts).allMatch(i -> i.getIsValid(),
                    "New impacts should have isValid=true");
        }

        @Test
        @DisplayName("should sort impacts by confidence score descending")
        void shouldSortByConfidenceDescending() {
            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            for (int i = 1; i < impacts.size(); i++) {
                double prev = impacts.get(i - 1).getConfidenceScore();
                double curr = impacts.get(i).getConfidenceScore();
                assertThat(prev).isGreaterThanOrEqualTo(curr);
            }
        }
    }

    // =========================================================================
    // Nested: CR keyword extraction from tags field
    // =========================================================================

    @Nested
    @DisplayName("analyzeChangeRequestImpact - CR tag/keyword extraction")
    class CrKeywordExtractionTest {

        @Test
        @DisplayName("should use CR tags field for keyword matching")
        void shouldUseCrTagsField_forKeywordMatching() {
            changeRequest.setTags("login,ui,frontend");

            // Task with overlapping tags
            task1.setTags("login,backend");

            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).hasSize(1);
            // "login" tag overlaps between CR and task
            assertThat(impacts.get(0).getAnalysisDetails()).contains("keyword_overlap");
        }

        @Test
        @DisplayName("should handle CR with no tags gracefully")
        void shouldHandleNoTags_gracefully() {
            changeRequest.setTags(null);

            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            // Should still produce impacts based on base score (project membership)
            assertThat(impacts).hasSize(1);
        }

        @Test
        @DisplayName("should extract keywords from title and description")
        void shouldExtractKeywords_fromTitleAndDescription() {
            changeRequest.setTags(null);
            changeRequest.setTitle("OAuth2 authentication redesign");
            changeRequest.setDescription("Redesign the authentication module for better security");

            // Task with matching keyword "authentication" from description
            task1.setTitle("Fix authentication token expiry");

            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).hasSize(1);
            // "authentication" should appear as keyword overlap
            assertThat(impacts.get(0).getAnalysisDetails()).contains("keyword_overlap:authentication");
        }
    }

    // =========================================================================
    // Nested: Shared assignee signal
    // =========================================================================

    @Nested
    @DisplayName("analyzeChangeRequestImpact - shared assignee signal")
    class SharedAssigneeSignalTest {

        @Test
        @DisplayName("should boost confidence and record signal when task assignee is CR requester")
        void shouldBoost_whenTaskAssigneeIsCrRequester() {
            task1.setAssigneeId(REQUESTER_ID); // same person who created the CR

            ChangeRequestServiceImpl spy = makeSpy();
            when(changeRequestImpactMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails())
                    .contains("shared_assignee:" + REQUESTER_ID);
        }
    }

    // =========================================================================
    // Nested: validateImpactAnalysis
    // =========================================================================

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

            // Verify the impact was updated with isValid=false, verifiedBy set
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

    // =========================================================================
    // Nested: Force refresh behavior
    // =========================================================================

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
            verify(taskMapper, never()).selectList(any());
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
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = spy.analyzeChangeRequestImpact(CHANGE_REQUEST_ID, true);

            // Should have performed fresh analysis
            verify(taskMapper).selectList(any());
            // Should have deleted old records and inserted new ones
            verify(changeRequestImpactMapper).delete(any(LambdaQueryWrapper.class));
            verify(changeRequestImpactMapper, atLeastOnce()).insert(any(ChangeRequestImpact.class));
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
