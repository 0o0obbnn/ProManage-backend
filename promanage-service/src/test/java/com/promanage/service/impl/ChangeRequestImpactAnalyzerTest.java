package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentTag;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TaskDependency;
import com.promanage.service.entity.TestCase;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.mapper.TaskDependencyMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.TestCaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChangeRequestImpactAnalyzer - 变更请求影响分析测试")
class ChangeRequestImpactAnalyzerTest {

    @Mock
    private TaskMapper taskMapper;
    @Mock
    private DocumentMapper documentMapper;
    @Mock
    private TaskDependencyMapper taskDependencyMapper;
    @Mock
    private DocumentTagMapper documentTagMapper;
    @Mock
    private TestCaseMapper testCaseMapper;
    @Mock
    private ObjectMapper objectMapper;

    private ObjectMapper realMapper = new ObjectMapper();

    @InjectMocks
    private ChangeRequestImpactAnalyzer analyzer;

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
        lenient().when(testCaseMapper.selectList(any())).thenReturn(Collections.emptyList());
        lenient().when(taskDependencyMapper.selectList(any())).thenReturn(Collections.emptyList());
        lenient().when(documentTagMapper.selectList(any())).thenReturn(Collections.emptyList());
        try {
            lenient().when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> {
                try { return realMapper.writeValueAsString(inv.getArgument(0)); }
                catch (Exception e) { return "{}"; }
            });
        } catch (com.fasterxml.jackson.core.JsonProcessingException ignored) {}

        changeRequest = new ChangeRequest();
        changeRequest.setId(CHANGE_REQUEST_ID);
        changeRequest.setTitle("Redesign user login flow");
        changeRequest.setDescription("Update the authentication UI and API endpoints");
        changeRequest.setProjectId(PROJECT_ID);
        changeRequest.setStatus(ChangeRequestStatus.DRAFT.getCode());
        changeRequest.setRequesterId(REQUESTER_ID);
        changeRequest.setDeleted(false);

        task1 = new Task();
        task1.setId(201L);
        task1.setTitle("Implement OAuth2 integration");
        task1.setProjectId(PROJECT_ID);
        task1.setStatus(0);
        task1.setDeleted(false);
        task1.setTags("authentication,oauth2");

        task2 = new Task();
        task2.setId(202L);
        task2.setTitle("Update session management");
        task2.setProjectId(PROJECT_ID);
        task2.setStatus(1);
        task2.setDeleted(false);
        task2.setTags("login,session");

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

    @Nested
    @DisplayName("analyze - basic scenarios")
    class AnalyzeBasicTest {

        @Test
        @DisplayName("should return real impacts based on actual project tasks and documents")
        void shouldReturnRealImpacts_whenAnalyzingChangeRequest() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            List<String> entityTitles = impacts.stream()
                    .map(ChangeRequestImpact::getEntityTitle)
                    .toList();

            assertThat(entityTitles)
                    .as("Impact titles must come from real project data, not hardcoded values")
                    .doesNotContain("项目文档", "项目任务");

            assertThat(entityTitles)
                    .contains("Implement OAuth2 integration", "Update session management",
                            "Authentication API Specification", "Login UI Design Document");
        }

        @Test
        @DisplayName("should include task impacts when project has tasks")
        void shouldIncludeTaskImpacts_whenProjectHasTasks() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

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
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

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
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).isEmpty();
        }

        @Test
        @DisplayName("should exclude unrelated project entities when no impact signals match")
        void shouldExcludeUnrelatedEntities_whenNoImpactSignalsMatch() {
            changeRequest.setTitle("Upgrade invoice export");
            changeRequest.setDescription("Change CSV delimiter handling for accounting reports");
            changeRequest.setTags("billing,csv");

            Task unrelatedTask = new Task();
            unrelatedTask.setId(250L);
            unrelatedTask.setTitle("Polish avatar upload layout");
            unrelatedTask.setProjectId(PROJECT_ID);
            unrelatedTask.setDeleted(false);

            Document unrelatedDocument = new Document();
            unrelatedDocument.setId(350L);
            unrelatedDocument.setTitle("Mobile onboarding copy guide");
            unrelatedDocument.setSummary("Signup wording and welcome text");
            unrelatedDocument.setProjectId(PROJECT_ID);
            unrelatedDocument.setDeleted(false);

            TestCase unrelatedTestCase = new TestCase();
            unrelatedTestCase.setId(450L);
            unrelatedTestCase.setTitle("Avatar upload accepts png file");
            unrelatedTestCase.setProjectId(PROJECT_ID);

            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(unrelatedTask));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(unrelatedDocument));
            when(testCaseMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(unrelatedTestCase));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).isEmpty();
        }

        @Test
        @DisplayName("should set correct entity IDs matching real task and document IDs")
        void shouldSetCorrectEntityIds_whenCreatingImpacts() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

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

    @Nested
    @DisplayName("analyze - task dependency influence")
    class TaskDependencyInfluenceTest {

        @Test
        @DisplayName("should increase confidence for tasks with dependents")
        void shouldIncreaseConfidence_forTasksWithDependents() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            TaskDependency dep = new TaskDependency();
            dep.setId(1L);
            dep.setPrerequisiteTaskId(task1.getId());
            dep.setDependentTaskId(999L);
            when(taskDependencyMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(dep));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails()).contains("has_dependents");
        }

        @Test
        @DisplayName("should increase confidence more for tasks with more dependents")
        void shouldIncreaseMore_forMoreDependents() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<TaskDependency> deps = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                TaskDependency dep = new TaskDependency();
                dep.setId((long) i);
                dep.setDependentTaskId(task1.getId());
                deps.add(dep);
            }
            when(taskDependencyMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(deps);

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails()).contains("has_dependents:count=3");
        }
    }

    @Nested
    @DisplayName("analyze - document tag/keyword overlap")
    class DocumentTagOverlapTest {

        @Test
        @DisplayName("should record document tag presence in analysis details")
        void shouldRecordDocumentTagPresence() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1));

            DocumentTag tag = new DocumentTag();
            tag.setId(1L);
            tag.setDocumentId(doc1.getId());
            tag.setTagId(50L);
            when(documentTagMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(tag));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails()).contains("has_document_tags");
        }

        @Test
        @DisplayName("should boost confidence when CR keywords overlap with document title")
        void shouldBoostConfidence_whenKeywordsOverlapWithDocTitle() {
            changeRequest.setTitle("Fix authentication bug");
            changeRequest.setDescription("The authentication module has a security flaw");
            changeRequest.setTags("auth,security");

            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails()).contains("keyword_overlap");
            assertThat(impacts.get(0).getConfidenceScore()).isGreaterThan(0.3);
        }
    }

    @Nested
    @DisplayName("analyze - test case relations")
    class TestCaseRelationTest {

        @Test
        @DisplayName("should boost confidence for test cases with linked requirements")
        void shouldBoostConfidence_forLinkedRequirements() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            TestCase tc = new TestCase();
            tc.setId(401L);
            tc.setTitle("Login authentication test");
            tc.setProjectId(PROJECT_ID);
            tc.setRequirementId(55L);
            when(testCaseMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(tc));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            List<ChangeRequestImpact> tcImpacts = impacts.stream()
                    .filter(i -> "TEST_CASE".equals(i.getEntityType())).toList();
            assertThat(tcImpacts).hasSize(1);
            assertThat(tcImpacts.get(0).getAnalysisDetails()).contains("linked_requirement:55");
        }

        @Test
        @DisplayName("should boost confidence for test cases with linked task in same project")
        void shouldBoostConfidence_forLinkedTaskInSameProject() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            TestCase tc = new TestCase();
            tc.setId(402L);
            tc.setTitle("Session management test");
            tc.setProjectId(PROJECT_ID);
            tc.setTaskId(task1.getId());
            when(testCaseMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(tc));
            when(taskMapper.selectById(task1.getId())).thenReturn(task1);

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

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

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            List<ChangeRequestImpact> tcImpacts = impacts.stream()
                    .filter(i -> "TEST_CASE".equals(i.getEntityType())).toList();
            assertThat(tcImpacts).hasSize(1);
            assertThat(tcImpacts.get(0).getAnalysisDetails()).contains("keyword_overlap");
        }
    }

    @Nested
    @DisplayName("analyze - confidence and analysis details")
    class ConfidenceMetadataTest {

        @Test
        @DisplayName("should set analysis version to v3.0")
        void shouldSetAnalysisVersion_v3() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).isNotEmpty();
            assertThat(impacts)
                    .allMatch(i -> "v3.0".equals(i.getAnalysisVersion()),
                            "All impacts should have analysis version v3.0");
        }

        @Test
        @DisplayName("should set confidence score between 0 and 1")
        void shouldSetConfidenceScore_betweenZeroAndOne() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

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
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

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
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
            String details = impacts.get(0).getAnalysisDetails();
            assertThat(details).isNotNull();
            assertThat(details).contains("\"version\"");
            assertThat(details).contains("\"algorithm\"");
            assertThat(details).contains("\"matchedSignals\"");
            assertThat(details).contains("\"entityType\"");
        }

        @Test
        @DisplayName("should set isVerified to false and isValid to true for new impacts")
        void shouldSetVerificationDefaults() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).isNotEmpty();
            assertThat(impacts).allMatch(i -> !i.getIsVerified(),
                    "New impacts should have isVerified=false");
            assertThat(impacts).allMatch(i -> i.getIsValid(),
                    "New impacts should have isValid=true");
        }

        @Test
        @DisplayName("should sort impacts by confidence score descending")
        void shouldSortByConfidenceDescending() {
            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1, task2));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(doc1, doc2));

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            for (int i = 1; i < impacts.size(); i++) {
                double prev = impacts.get(i - 1).getConfidenceScore();
                double curr = impacts.get(i).getConfidenceScore();
                assertThat(prev).isGreaterThanOrEqualTo(curr);
            }
        }
    }

    @Nested
    @DisplayName("analyze - CR tag/keyword extraction")
    class CrKeywordExtractionTest {

        @Test
        @DisplayName("should use CR tags field for keyword matching")
        void shouldUseCrTagsField_forKeywordMatching() {
            changeRequest.setTags("login,ui,frontend");
            task1.setTags("login,backend");

            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails()).contains("keyword_overlap");
        }

        @Test
        @DisplayName("should handle CR with no tags gracefully")
        void shouldHandleNoTags_gracefully() {
            changeRequest.setTags(null);

            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
        }

        @Test
        @DisplayName("should extract keywords from title and description")
        void shouldExtractKeywords_fromTitleAndDescription() {
            changeRequest.setTags(null);
            changeRequest.setTitle("OAuth2 authentication redesign");
            changeRequest.setDescription("Redesign the authentication module for better security");
            task1.setTitle("Fix authentication token expiry");

            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails()).contains("keyword_overlap:authentication");
        }
    }

    @Nested
    @DisplayName("analyze - shared assignee signal")
    class SharedAssigneeSignalTest {

        @Test
        @DisplayName("should boost confidence and record signal when task assignee is CR requester")
        void shouldBoost_whenTaskAssigneeIsCrRequester() {
            task1.setAssigneeId(REQUESTER_ID);

            when(taskMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(task1));
            when(documentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<ChangeRequestImpact> impacts = analyzer.analyze(changeRequest);

            assertThat(impacts).hasSize(1);
            assertThat(impacts.get(0).getAnalysisDetails())
                    .contains("shared_assignee:" + REQUESTER_ID);
        }
    }
}
