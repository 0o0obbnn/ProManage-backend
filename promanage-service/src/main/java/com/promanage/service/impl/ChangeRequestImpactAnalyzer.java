package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChangeRequestImpactAnalyzer {

    private final TaskMapper taskMapper;
    private final DocumentMapper documentMapper;
    private final TaskDependencyMapper taskDependencyMapper;
    private final DocumentTagMapper documentTagMapper;
    private final TestCaseMapper testCaseMapper;
    private final ObjectMapper objectMapper;

    private static final String ANALYSIS_VERSION = "v3.0";

    public List<ChangeRequestImpact> analyze(ChangeRequest changeRequest) {
        List<ChangeRequestImpact> impacts = new ArrayList<>();
        Long projectId = changeRequest.getProjectId();

        List<Task> tasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getProjectId, projectId).eq(Task::getDeleted, false));
        List<Document> documents = documentMapper.selectList(new LambdaQueryWrapper<Document>()
                .eq(Document::getProjectId, projectId).eq(Document::getDeleted, false));
        List<TestCase> testCases = testCaseMapper.selectList(new LambdaQueryWrapper<TestCase>()
                .eq(TestCase::getProjectId, projectId));

        Set<String> crKeywords = extractChangeRequestKeywords(changeRequest);

        for (Task task : tasks) {
            List<String> signals = new ArrayList<>();
            double confidence = computeTaskConfidence(task, changeRequest, crKeywords, signals);
            if (confidence > 0.1) {
                impacts.add(buildImpact("TASK", task.getId(), task.getTitle(),
                        confidence, "变更可能影响此任务的执行", signals));
            }
        }

        for (Document doc : documents) {
            List<String> signals = new ArrayList<>();
            double confidence = computeDocumentConfidence(doc, changeRequest, crKeywords, signals);
            if (confidence > 0.1) {
                impacts.add(buildImpact("DOCUMENT", doc.getId(), doc.getTitle(),
                        confidence, "变更可能需要更新此文档", signals));
            }
        }

        for (TestCase tc : testCases) {
            List<String> signals = new ArrayList<>();
            double confidence = computeTestCaseConfidence(tc, changeRequest, crKeywords, signals);
            if (confidence > 0.1) {
                impacts.add(buildImpact("TEST_CASE", tc.getId(), tc.getTitle(),
                        confidence, "变更可能影响此测试用例的验证结果", signals));
            }
        }

        impacts.sort((a, b) -> Double.compare(
                b.getConfidenceScore() != null ? b.getConfidenceScore() : 0,
                a.getConfidenceScore() != null ? a.getConfidenceScore() : 0));

        return impacts;
    }

    private Set<String> extractChangeRequestKeywords(ChangeRequest cr) {
        Set<String> keywords = new HashSet<>();
        if (cr.getTags() != null && !cr.getTags().isBlank()) {
            Arrays.stream(cr.getTags().split("[,，]"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(String::toLowerCase)
                    .forEach(keywords::add);
        }
        Set<String> stopWords = Set.of("the", "a", "an", "of", "in", "to", "for", "and", "or",
                "is", "are", "was", "were", "be", "been", "being", "have", "has", "had",
                "do", "does", "did", "will", "would", "shall", "should", "may", "might",
                "can", "could", "on", "at", "by", "with", "from", "as", "into", "through");
        extractTokens(cr.getTitle(), stopWords, keywords);
        extractTokens(cr.getDescription(), stopWords, keywords);
        return keywords;
    }

    private void extractTokens(String text, Set<String> stopWords, Set<String> target) {
        if (text == null || text.isBlank()) return;
        Arrays.stream(text.toLowerCase().split("[\\s\\p{Punct}]+"))
                .filter(s -> s.length() >= 2)
                .filter(s -> !stopWords.contains(s))
                .forEach(target::add);
    }

    private double keywordOverlapScore(Set<String> sourceKeywords, Set<String> targetKeywords) {
        if (sourceKeywords.isEmpty() || targetKeywords.isEmpty()) return 0.0;
        long overlap = sourceKeywords.stream()
                .filter(targetKeywords::contains)
                .count();
        return (double) overlap / Math.max(sourceKeywords.size(), targetKeywords.size());
    }

    private Set<String> extractTargetKeywords(Task task) {
        Set<String> kw = new HashSet<>();
        if (task.getTags() != null && !task.getTags().isBlank()) {
            Arrays.stream(task.getTags().split("[,，]"))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .map(String::toLowerCase).forEach(kw::add);
        }
        extractTokens(task.getTitle(), Set.of(), kw);
        return kw;
    }

    private Set<String> extractTargetKeywords(Document doc) {
        Set<String> kw = new HashSet<>();
        extractTokens(doc.getTitle(), Set.of(), kw);
        if (doc.getSummary() != null) {
            extractTokens(doc.getSummary(), Set.of(), kw);
        }
        return kw;
    }

    private Set<String> extractTargetKeywords(TestCase tc) {
        Set<String> kw = new HashSet<>();
        if (tc.getTags() != null && !tc.getTags().isBlank()) {
            Arrays.stream(tc.getTags().split("[,，]"))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .map(String::toLowerCase).forEach(kw::add);
        }
        extractTokens(tc.getTitle(), Set.of(), kw);
        return kw;
    }

    private List<String> findOverlappingKeywords(Set<String> source, Set<String> target) {
        return source.stream().filter(target::contains).sorted().toList();
    }

    private double computeTaskConfidence(Task task, ChangeRequest cr, Set<String> crKeywords,
                                          List<String> matchedSignals) {
        double score = 0.3;

        Set<String> taskKeywords = extractTargetKeywords(task);
        double overlap = keywordOverlapScore(crKeywords, taskKeywords);
        if (overlap > 0) {
            score += 0.25 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, taskKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        if (cr.getRequesterId() != null && cr.getRequesterId().equals(task.getAssigneeId())) {
            score += 0.2;
            matchedSignals.add("shared_assignee:" + task.getAssigneeId());
        }

        List<TaskDependency> deps = taskDependencyMapper.selectList(
                new LambdaQueryWrapper<TaskDependency>()
                        .eq(TaskDependency::getDependentTaskId, task.getId()));
        if (!deps.isEmpty()) {
            score += Math.min(0.15, 0.05 * deps.size());
            matchedSignals.add("has_dependents:count=" + deps.size());
        }

        if (cr.getTitle() != null && task.getTitle() != null) {
            Set<String> crTitleTokens = new HashSet<>();
            extractTokens(cr.getTitle(), Set.of(), crTitleTokens);
            Set<String> taskTitleTokens = new HashSet<>();
            extractTokens(task.getTitle(), Set.of(), taskTitleTokens);
            double titleOverlap = keywordOverlapScore(crTitleTokens, taskTitleTokens);
            if (titleOverlap > 0.2) {
                score += 0.1;
                findOverlappingKeywords(crTitleTokens, taskTitleTokens)
                        .forEach(k -> matchedSignals.add("title_overlap:" + k));
            }
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private double computeDocumentConfidence(Document doc, ChangeRequest cr, Set<String> crKeywords,
                                              List<String> matchedSignals) {
        double score = 0.3;

        List<DocumentTag> docTags = documentTagMapper.selectList(
                new LambdaQueryWrapper<DocumentTag>()
                        .eq(DocumentTag::getDocumentId, doc.getId()));
        Set<String> docKeywords = extractTargetKeywords(doc);

        double overlap = keywordOverlapScore(crKeywords, docKeywords);
        if (overlap > 0) {
            score += 0.25 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, docKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        if (!docTags.isEmpty()) {
            matchedSignals.add("has_document_tags:count=" + docTags.size());
        }

        if (cr.getProjectId() != null && cr.getProjectId().equals(doc.getProjectId())) {
            score += 0.1;
            matchedSignals.add("same_project:" + cr.getProjectId());
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private double computeTestCaseConfidence(TestCase tc, ChangeRequest cr, Set<String> crKeywords,
                                              List<String> matchedSignals) {
        double score = 0.2;

        if (tc.getRequirementId() != null) {
            score += 0.2;
            matchedSignals.add("linked_requirement:" + tc.getRequirementId());
        }

        if (tc.getTaskId() != null && cr.getProjectId() != null) {
            Task task = taskMapper.selectById(tc.getTaskId());
            if (task != null && task.getProjectId().equals(cr.getProjectId())) {
                score += 0.15;
                matchedSignals.add("linked_task_in_project:" + tc.getTaskId());
            }
        }

        Set<String> tcKeywords = extractTargetKeywords(tc);
        double overlap = keywordOverlapScore(crKeywords, tcKeywords);
        if (overlap > 0) {
            score += 0.2 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, tcKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private ChangeRequestImpact buildImpact(String type, Long entityId, String title,
                                             double confidence, String description,
                                             List<String> matchedSignals) {
        ChangeRequestImpact impact = new ChangeRequestImpact();
        impact.setEntityType(type);
        impact.setEntityId(entityId);
        impact.setEntityTitle(title);
        impact.setImpactDescription(description);
        impact.setImpactLevel(resolveImpactLevel(confidence));
        impact.setConfidenceScore(confidence);
        impact.setIsVerified(false);
        impact.setAnalysisVersion(ANALYSIS_VERSION);
        impact.setAnalysisDetails(buildAnalysisDetails(type, matchedSignals));
        impact.setIsValid(true);
        return impact;
    }

    private String resolveImpactLevel(double confidence) {
        if (confidence >= 0.8) {
            return "HIGH";
        }
        if (confidence >= 0.5) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private String buildAnalysisDetails(String entityType, List<String> matchedSignals) {
        try {
            Map<String, Object> details = new HashMap<>();
            details.put("version", ANALYSIS_VERSION);
            details.put("algorithm", "keyword_overlap_with_dependency_chain");
            details.put("matchedSignals", matchedSignals);
            details.put("entityType", entityType);
            details.put("analyzedAt", LocalDateTime.now().toString());
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize analysis details", e);
            return "{\"version\":\"" + ANALYSIS_VERSION + "\",\"error\":\"serialization_failed\"}";
        }
    }
}
