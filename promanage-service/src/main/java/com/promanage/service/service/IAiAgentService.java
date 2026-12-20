package com.promanage.service.service;

import com.promanage.dto.AIGenerationRequest;
import com.promanage.dto.ReviewDecisionRequest;
import com.promanage.dto.AIGenerationResponse;
import com.promanage.dto.AIGenerationTaskResponse;
import com.promanage.dto.ReviewDecisionResponse;
import com.promanage.dto.ReviewQueueResponse;
import com.promanage.common.result.PageResult;

public interface IAiAgentService {

    AIGenerationResponse triggerGeneration(AIGenerationRequest request, Long organizationId);

    ReviewDecisionResponse submitReviewDecision(String threadId, ReviewDecisionRequest request, Long organizationId);

    void cancelTask(String threadId, Long organizationId);

    AIGenerationTaskResponse getTaskStatus(String jobId, Long organizationId);

    PageResult<ReviewQueueResponse> getReviewQueue(Long projectId, Integer page, Integer size, Long organizationId);
}
