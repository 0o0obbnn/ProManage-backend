package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.dto.AIGenerationRequest;
import com.promanage.dto.ReviewDecisionRequest;
import com.promanage.dto.AIGenerationResponse;
import com.promanage.dto.AIGenerationTaskResponse;
import com.promanage.dto.ReviewDecisionResponse;
import com.promanage.dto.ReviewQueueResponse;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.AiThreadStatus;
import com.promanage.common.enums.JobStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.service.entity.AiThreadMetadata;
import com.promanage.service.entity.Job;
import com.promanage.service.mapper.AiThreadMetadataMapper;
import com.promanage.service.mapper.JobMapper;
import com.promanage.service.service.IAiAgentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AiAgentServiceImpl implements IAiAgentService {

    private final JobMapper jobMapper;
    private final AiThreadMetadataMapper aiThreadMetadataMapper;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    public AiAgentServiceImpl(JobMapper jobMapper, AiThreadMetadataMapper aiThreadMetadataMapper, ObjectMapper objectMapper) {
        this.jobMapper = jobMapper;
        this.aiThreadMetadataMapper = aiThreadMetadataMapper;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AIGenerationResponse triggerGeneration(AIGenerationRequest request, Long organizationId) {
        Job job = new Job();
        String jobId = UUID.randomUUID().toString();
        job.setJobId(jobId);
        job.setType("TEST_CASE_GENERATION");
        job.setStatus(JobStatus.PENDING.getCode());
        job.setOrganizationId(organizationId);
        job.setCreatedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());

        try {
            job.setPayload(objectMapper.writeValueAsString(request));
        } catch (Exception e) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "Failed to serialize payload");
        }

        jobMapper.insert(job);

        String threadId = UUID.randomUUID().toString();
        AiThreadMetadata threadMetadata = new AiThreadMetadata();
        threadMetadata.setThreadId(threadId);
        threadMetadata.setJobId(jobId);
        threadMetadata.setStatus(AiThreadStatus.RUNNING.getApiValue());
        threadMetadata.setOrganizationId(organizationId);
        threadMetadata.setCreateTime(LocalDateTime.now());
        threadMetadata.setUpdateTime(LocalDateTime.now());

        aiThreadMetadataMapper.insert(threadMetadata);

        try {
            String url = "http://langgraph-service/api/v1/tasks/test-case-generation";
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            Map<String, Object> body = new HashMap<>();
            body.put("thread_id", threadId);
            body.put("job_id", jobId);
            body.put("request", request);
            
            HttpEntity<Map<String, Object>> httpEntity = new HttpEntity<>(body, headers);
            restTemplate.postForEntity(url, httpEntity, String.class);
        } catch (Exception e) {
            log.error("Failed to notify langgraph service", e);
            throw new BusinessException(ResultCode.AI_SERVICE_UNAVAILABLE, "LangGraph 服务不可达");
        }

        return new AIGenerationResponse()
                .setJobId(jobId)
                .setThreadId(threadId)
                .setStatus(JobStatus.PENDING)
                .setCreatedAt(job.getCreatedAt());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewDecisionResponse submitReviewDecision(String threadId, ReviewDecisionRequest request, Long organizationId) {
        AiThreadMetadata threadMetadata = aiThreadMetadataMapper.selectById(threadId);
        if (threadMetadata == null || !threadMetadata.getOrganizationId().equals(organizationId)) {
            throw new BusinessException(ResultCode.THREAD_NOT_FOUND, "threadId 不存在或已过期");
        }
        
        if (!AiThreadStatus.PENDING_REVIEW.getApiValue().equals(threadMetadata.getStatus())) {
            throw new BusinessException(ResultCode.THREAD_NOT_INTERRUPTED, "线程不在挂起状态");
        }

        try {
            String url = "http://langgraph-service/api/v1/threads/" + threadId + "/resume";
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<ReviewDecisionRequest> httpEntity = new HttpEntity<>(request, headers);
            restTemplate.postForEntity(url, httpEntity, String.class);
        } catch (Exception e) {
            log.error("Failed to submit review decision", e);
            throw new BusinessException(ResultCode.OPERATION_FAILED, "Failed to submit review decision");
        }

        return new ReviewDecisionResponse()
                .setThreadId(threadId)
                .setStatus(AiThreadStatus.RUNNING)
                .setMessage("Decision submitted successfully");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelTask(String threadId, Long organizationId) {
        AiThreadMetadata threadMetadata = aiThreadMetadataMapper.selectById(threadId);
        if (threadMetadata == null || !threadMetadata.getOrganizationId().equals(organizationId)) {
            throw new BusinessException(ResultCode.THREAD_NOT_FOUND, "threadId 不存在或已过期");
        }

        try {
            String url = "http://langgraph-service/api/v1/threads/" + threadId + "/cancel";
            restTemplate.postForEntity(url, null, String.class);
        } catch (Exception e) {
            log.error("Failed to cancel task", e);
            throw new BusinessException(ResultCode.OPERATION_FAILED, "Failed to cancel task");
        }
    }

    @Override
    public AIGenerationTaskResponse getTaskStatus(String jobId, Long organizationId) {
        LambdaQueryWrapper<Job> jobQuery = new LambdaQueryWrapper<>();
        jobQuery.eq(Job::getJobId, jobId)
                .eq(Job::getOrganizationId, organizationId);
        Job job = jobMapper.selectOne(jobQuery);
        
        if (job == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "Job not found");
        }

        LambdaQueryWrapper<AiThreadMetadata> threadQuery = new LambdaQueryWrapper<>();
        threadQuery.eq(AiThreadMetadata::getJobId, jobId)
                   .eq(AiThreadMetadata::getOrganizationId, organizationId);
        AiThreadMetadata thread = aiThreadMetadataMapper.selectOne(threadQuery);
        
        String threadId = thread != null ? thread.getThreadId() : null;

        AIGenerationTaskResponse response = new AIGenerationTaskResponse()
                .setJobId(jobId)
                .setThreadId(threadId)
                .setStatus(JobStatus.getByCode(job.getStatus()))
                .setCurrentNode(null)
                .setProgressPercent(job.getProgress() != null ? job.getProgress().multiply(new java.math.BigDecimal("100")).intValue() : 0)
                .setErrorMessage(job.getError())
                .setCreatedAt(job.getCreatedAt())
                .setUpdatedAt(job.getUpdatedAt());

        response.setCoverage(null);

        return response;
    }

    @Override
    public PageResult<ReviewQueueResponse> getReviewQueue(Long projectId, Integer page, Integer size, Long organizationId) {
        Page<AiThreadMetadata> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<AiThreadMetadata> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AiThreadMetadata::getStatus, AiThreadStatus.PENDING_REVIEW.getApiValue())
                    .eq(organizationId != null, AiThreadMetadata::getOrganizationId, organizationId);

        if (projectId != null) {
            queryWrapper.inSql(AiThreadMetadata::getJobId, 
                "SELECT job_id FROM tb_job WHERE payload LIKE '%\"projectId\":" + projectId + "%'");
        }

        Page<AiThreadMetadata> resultPage = aiThreadMetadataMapper.selectPage(pageParam, queryWrapper);

        List<String> jobIds = resultPage.getRecords().stream().map(AiThreadMetadata::getJobId).collect(Collectors.toList());
        Map<String, Job> jobMap = new HashMap<>();
        if (!jobIds.isEmpty()) {
            LambdaQueryWrapper<Job> jq = new LambdaQueryWrapper<>();
            jq.in(Job::getJobId, jobIds);
            List<Job> jobs = jobMapper.selectList(jq);
            jobs.forEach(j -> jobMap.put(j.getJobId(), j));
        }

        List<ReviewQueueResponse> responses = resultPage.getRecords().stream().map(metadata -> {
            Long threadProjectId = projectId;
            Job job = jobMap.get(metadata.getJobId());
            if (threadProjectId == null && job != null && job.getPayload() != null) {
                try {
                    JsonNode node = objectMapper.readTree(job.getPayload());
                    if (node.has("projectId")) {
                        threadProjectId = node.get("projectId").asLong();
                    }
                } catch (Exception e) {
                    log.error("Failed to parse project id from job payload", e);
                    throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, "Failed to parse job payload");
                }
            }
            ReviewQueueResponse response = new ReviewQueueResponse()
                    .setThreadId(metadata.getThreadId())
                    .setJobId(metadata.getJobId())
                    .setProjectId(threadProjectId)
                    .setStatus(AiThreadStatus.PENDING_REVIEW)
                    .setDraftCount(null)
                    .setAiConfidence(null)
                    .setCoverageSummary(null)
                    .setGeneratorName(null)
                    .setCreatedAt(metadata.getCreateTime());
            return response;
        }).collect(Collectors.toList());

        return PageResult.of(responses, resultPage.getTotal(), page, size);
    }
}
