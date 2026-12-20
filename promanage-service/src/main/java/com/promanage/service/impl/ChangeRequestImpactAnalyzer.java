package com.promanage.service.impl;

import java.util.Locale;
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

    public List<ChangeRequestImpact> analyze(final ChangeRequest changeRequest) {
        final List<ChangeRequestImpact> impacts = new ArrayList<>();
        final Long projectId = changeRequest.getProjectId();

        final List<Task> tasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getProjectId, projectId).eq(Task::getDeleted, false));
        final List<Document> documents = documentMapper.selectList(new LambdaQueryWrapper<Document>()
                .eq(Document::getProjectId, projectId).eq(Document::getDeleted, false));
        final List<TestCase> testCases = testCaseMapper.selectList(new LambdaQueryWrapper<TestCase>()
                .eq(TestCase::getProjectId, projectId));

        final Set<String> crKeywords = extractChangeRequestKeywords(changeRequest);

        for (final Task task : tasks) {
            final List<String> signals = new ArrayList<>();
            final double confidence = computeTaskConfidence(task, changeRequest, crKeywords, signals);
            if (confidence > 0.1) {
                impacts.add(buildImpact("TASK", task.getId(), task.getTitle(),
                        confidence, "变更可能影响此任务的执行", signals));
            }
        }

        for (final Document doc : documents) {
            final List<String> signals = new ArrayList<>();
            final double confidence = computeDocumentConfidence(doc, crKeywords, signals);
            if (confidence > 0.1) {
                impacts.add(buildImpact("DOCUMENT", doc.getId(), doc.getTitle(),
                        confidence, "变更可能需要更新此文档", signals));
            }
        }

        for (final TestCase tc : testCases) {
            final List<String> signals = new ArrayList<>();
            final double confidence = computeTestCaseConfidence(tc, changeRequest, crKeywords, signals);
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

    private Set<String> extractChangeRequestKeywords(final ChangeRequest cr) {
        final Set<String> keywords = new HashSet<>();
        if (cr.getTags() != null && !cr.getTags().isBlank()) {
            Arrays.stream(cr.getTags().split("[,，]"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(String::toLowerCase)
                    .forEach(keywords::add);
        }
        final Set<String> stopWords = Set.of("the", "a", "an", "of", "in", "to", "for", "and", "or",
                "is", "are", "was", "were", "be", "been", "being", "have", "has", "had",
                "do", "does", "did", "will", "would", "shall", "should", "may", "might",
                "can", "could", "on", "at", "by", "with", "from", "as", "into", "through");
        extractTokens(cr.getTitle(), stopWords, keywords);
        extractTokens(cr.getDescription(), stopWords, keywords);
        return keywords;
    }

    private void extractTokens(final String text, final Set<String> stopWords, final Set<String> target) {
        if (text == null || text.isBlank()) {
            return;
        }
        Arrays.stream(text.toLowerCase(Locale.ROOT).split("[\\s\\p{Punct}]+"))
                .filter(s -> s.length() >= 2)
                .filter(s -> !stopWords.contains(s))
                .forEach(target::add);
    }

    private double keywordOverlapScore(final Set<String> sourceKeywords, final Set<String> targetKeywords) {
        if (sourceKeywords.isEmpty() || targetKeywords.isEmpty()) {
            return 0.0;
        }
        final long overlap = sourceKeywords.stream()
                .filter(targetKeywords::contains)
                .count();
        return (double) overlap / Math.max(sourceKeywords.size(), targetKeywords.size());
    }

    private Set<String> extractTargetKeywords(final Task task) {
        final Set<String> kw = new HashSet<>();
        if (task.getTags() != null && !task.getTags().isBlank()) {
            Arrays.stream(task.getTags().split("[,，]"))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .map(String::toLowerCase).forEach(kw::add);
        }
        extractTokens(task.getTitle(), Set.of(), kw);
        return kw;
    }

    private Set<String> extractTargetKeywords(final Document doc) {
        final Set<String> kw = new HashSet<>();
        extractTokens(doc.getTitle(), Set.of(), kw);
        if (doc.getSummary() != null) {
            extractTokens(doc.getSummary(), Set.of(), kw);
        }
        return kw;
    }

    private Set<String> extractTargetKeywords(final TestCase tc) {
        final Set<String> kw = new HashSet<>();
        if (tc.getTags() != null && !tc.getTags().isBlank()) {
            Arrays.stream(tc.getTags().split("[,，]"))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .map(String::toLowerCase).forEach(kw::add);
        }
        extractTokens(tc.getTitle(), Set.of(), kw);
        return kw;
    }

    private List<String> findOverlappingKeywords(final Set<String> source, final Set<String> target) {
        return source.stream().filter(target::contains).sorted().toList();
    }

    private double computeTaskConfidence(final Task task, final ChangeRequest cr, final Set<String> crKeywords,
                                          final List<String> matchedSignals) {
        double score = 0.0;

        final Set<String> taskKeywords = extractTargetKeywords(task);
        final double overlap = keywordOverlapScore(crKeywords, taskKeywords);
        if (overlap > 0) {
            score += 0.25 + 0.25 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, taskKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        if (cr.getRequesterId() != null && cr.getRequesterId().equals(task.getAssigneeId())) {
            score += 0.2;
            matchedSignals.add("shared_assignee:" + task.getAssigneeId());
        }

        final List<TaskDependency> deps = taskDependencyMapper.selectList(
                new LambdaQueryWrapper<TaskDependency>()
                        .eq(TaskDependency::getDependentTaskId, task.getId()));
        if (!deps.isEmpty()) {
            score += Math.min(0.3, 0.15 * deps.size());
            matchedSignals.add("has_dependents:count=" + deps.size());
        }

        if (cr.getTitle() != null && task.getTitle() != null) {
            final Set<String> crTitleTokens = new HashSet<>();
            extractTokens(cr.getTitle(), Set.of(), crTitleTokens);
            final Set<String> taskTitleTokens = new HashSet<>();
            extractTokens(task.getTitle(), Set.of(), taskTitleTokens);
            final double titleOverlap = keywordOverlapScore(crTitleTokens, taskTitleTokens);
            if (titleOverlap > 0.2) {
                score += 0.15;
                findOverlappingKeywords(crTitleTokens, taskTitleTokens)
                        .forEach(k -> matchedSignals.add("title_overlap:" + k));
            }
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private double computeDocumentConfidence(final Document doc, final Set<String> crKeywords,
                                              final List<String> matchedSignals) {
        double score = 0.0;

        final List<DocumentTag> docTags = documentTagMapper.selectList(
                new LambdaQueryWrapper<DocumentTag>()
                        .eq(DocumentTag::getDocumentId, doc.getId()));
        final Set<String> docKeywords = extractTargetKeywords(doc);

        final double overlap = keywordOverlapScore(crKeywords, docKeywords);
        if (overlap > 0) {
            score += 0.25 + 0.25 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, docKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        if (!docTags.isEmpty()) {
            matchedSignals.add("has_document_tags:count=" + docTags.size());
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private double computeTestCaseConfidence(final TestCase tc, final ChangeRequest cr, final Set<String> crKeywords,
                                              final List<String> matchedSignals) {
        double score = 0.0;

        if (tc.getRequirementId() != null) {
            score += 0.2;
            matchedSignals.add("linked_requirement:" + tc.getRequirementId());
        }

        if (tc.getTaskId() != null && cr.getProjectId() != null) {
            final Task task = taskMapper.selectById(tc.getTaskId());
            if (task != null && task.getProjectId().equals(cr.getProjectId())) {
                score += 0.2;
                matchedSignals.add("linked_task_in_project:" + tc.getTaskId());
            }
        }

        final Set<String> tcKeywords = extractTargetKeywords(tc);
        final double overlap = keywordOverlapScore(crKeywords, tcKeywords);
        if (overlap > 0) {
            score += 0.25 + 0.25 * Math.min(overlap * 2, 1.0);
            findOverlappingKeywords(crKeywords, tcKeywords)
                    .forEach(k -> matchedSignals.add("keyword_overlap:" + k));
        }

        return Math.min(Math.round(score * 100.0) / 100.0, 1.0);
    }

    private ChangeRequestImpact buildImpact(final String type, final Long entityId, final String title,
                                             final double confidence, final String description,
                                             final List<String> matchedSignals) {
        final ChangeRequestImpact impact = new ChangeRequestImpact();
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

    private String resolveImpactLevel(final double confidence) {
        if (confidence >= 0.8) {
            return "HIGH";
        }
        if (confidence >= 0.5) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private String buildAnalysisDetails(final String entityType, final List<String> matchedSignals) {
        try {
            final Map<String, Object> details = new HashMap<>();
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
