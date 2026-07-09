package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.result.PageResult;
import com.promanage.dto.AIGenerationRequest;
import com.promanage.dto.AIGenerationResponse;
import com.promanage.dto.AIGenerationTaskResponse;
import com.promanage.dto.ReviewDecisionRequest;
import com.promanage.dto.ReviewDecisionResponse;
import com.promanage.dto.ReviewQueueResponse;
import com.promanage.infrastructure.security.CustomUserDetails;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.service.IAiAgentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1/projects/{projectId}/ai-agent")
@Tag(name = "AI Agent Controller", description = "AI Generation and Review Endpoints")
@RequiredArgsConstructor
public class AIGenerationController {

    private final IAiAgentService aiAgentService;

    private Long getCurrentOrganizationId() {
        return SecurityUtils.getCurrentUser()
                .filter(user -> user instanceof CustomUserDetails)
                .map(user -> ((CustomUserDetails) user).getOrganizationId())
                .orElse(0L); // Default fallback organization
    }

    @PostMapping("/tasks")
    @PreAuthorize("hasAuthority('ai:generate')")
    @Operation(summary = "Trigger AI Generation")
    public Result<AIGenerationResponse> triggerGeneration(
            @PathVariable Long projectId,
            @Valid @RequestBody AIGenerationRequest request) {
        // We can pass projectId if the request DTO doesn't have it, or just use organizationId.
        Long orgId = getCurrentOrganizationId();
        return Result.success(aiAgentService.triggerGeneration(request, orgId));
    }

    @GetMapping("/tasks/{jobId}")
    @PreAuthorize("hasAuthority('ai:view-log')")
    @Operation(summary = "Get Task Status")
    public Result<AIGenerationTaskResponse> getTaskStatus(
            @PathVariable Long projectId,
            @PathVariable String jobId) {
        Long orgId = getCurrentOrganizationId();
        return Result.success(aiAgentService.getTaskStatus(jobId, orgId));
    }

    @PostMapping("/tasks/{jobId}/cancel")
    @PreAuthorize("hasAuthority('ai:generate')")
    @Operation(summary = "Cancel Task")
    public Result<Void> cancelTask(
            @PathVariable Long projectId,
            @PathVariable String jobId) {
        Long orgId = getCurrentOrganizationId();
        aiAgentService.cancelTask(jobId, orgId);
        return Result.success();
    }

    @GetMapping("/reviews")
    @PreAuthorize("hasAuthority('ai:review')")
    @Operation(summary = "Get Review Queue")
    public Result<PageResult<ReviewQueueResponse>> getReviewQueue(
            @PathVariable Long projectId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        Long orgId = getCurrentOrganizationId();
        return Result.success(aiAgentService.getReviewQueue(projectId, page, size, orgId));
    }

    @PostMapping("/threads/{threadId}/review")
    @PreAuthorize("hasAuthority('ai:review')")
    @Operation(summary = "Submit Review Decision")
    public Result<ReviewDecisionResponse> submitReviewDecision(
            @PathVariable Long projectId,
            @PathVariable String threadId,
            @Valid @RequestBody ReviewDecisionRequest request) {
        Long orgId = getCurrentOrganizationId();
        return Result.success(aiAgentService.submitReviewDecision(threadId, request, orgId));
    }
}
