package com.promanage.api.controller;

import com.promanage.common.annotation.Idempotent;
import com.promanage.common.domain.Result;
import com.promanage.common.enums.JobStatus;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Job;
import com.promanage.service.job.JobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDateTime;

/**
 * 作业 API（ADR0006）
 * <p>
 * 异步作业提交（202+jobId）、查询、取消。
 * </p>
 *
 * @author ProManage Team
 */
@Tag(name = "作业", description = "异步作业提交/查询/取消（ADR0006）")
@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;

    @Operation(summary = "提交异步作业", description = "提交后返回 202 ACCEPTED + jobId + Location，客户端轮询 GET /jobs/{jobId} 查状态")
    @PostMapping
    @Idempotent
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Result<JobResponse>> submitJob(@RequestBody final JobSubmitRequest request) {
        final Long userId = SecurityUtils.getCurrentUserIdOrThrow();
        final Job job = jobService.submit(request.getType(), request.getPayload(), userId, resolveOrgId());
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/jobs/" + job.getJobId()))
                .body(Result.success(JobResponse.of(job)));
    }

    @Operation(summary = "查询作业状态")
    @GetMapping("/{jobId}")
    @PreAuthorize("isAuthenticated()")
    public Result<JobResponse> getJob(@PathVariable final String jobId) {
        final Job job = jobService.getJob(jobId);
        return Result.success(JobResponse.of(job));
    }

    @Operation(summary = "取消作业")
    @PostMapping("/{jobId}/cancel")
    @PreAuthorize("isAuthenticated()")
    public Result<JobResponse> cancel(@PathVariable final String jobId) {
        final Job job = jobService.cancel(jobId);
        return Result.success(JobResponse.of(job));
    }

    /** 从用户上下文解析组织 ID（默认 1L，测试环境兼容） */
    private Long resolveOrgId() {
        try {
            return 1L; // 治理版默认租户；转型期接 TenantContext
        } catch (Exception e) {
            return 1L;
        }
    }

    /** 作业提交请求 DTO */
    @Data
    public static class JobSubmitRequest {
        private String type;
        private String payload;
    }

    /** 作业响应 DTO（对齐 ADR0006 §6 查询契约） */
    @Data
    public static class JobResponse {
        private String jobId;
        private String type;
        private String status;
        private java.math.BigDecimal progress;
        private String resultRef;
        private String error;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        static JobResponse of(final Job job) {
            final JobResponse r = new JobResponse();
            r.jobId = job.getJobId();
            r.type = job.getType();
            final JobStatus status = JobStatus.getByCode(job.getStatus());
            if (status != null) {
                r.status = status.getApiValue();
            }
            r.progress = job.getProgress();
            r.resultRef = job.getResultRef();
            r.error = job.getError();
            r.createdAt = job.getCreatedAt();
            r.updatedAt = job.getUpdatedAt();
            return r;
        }
    }
}
