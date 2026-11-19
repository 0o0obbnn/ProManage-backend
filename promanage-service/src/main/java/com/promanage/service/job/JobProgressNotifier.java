package com.promanage.service.job;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.enums.JobStatus;
import com.promanage.service.IWebSocketMessageService;
import com.promanage.service.entity.Job;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 作业进度 WebSocket 推送器（ADR0006）
 * <p>
 * 作业状态/进度变更时推送给作业提交人，复用现有 {@link IWebSocketMessageService}（按用户推送），
 * 不新建 WS 栈。消息 relatedType={@code job}，content 为 JSON 字符串（jobId/status/progress），
 * 对应 ADR0006 的「订阅 job.{jobId}」语义（前端按 relatedType=job + jobId 过滤）。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Component
public class JobProgressNotifier {

    public static final String RELATED_TYPE = "job";

    private final IWebSocketMessageService webSocketMessageService;
    private final ObjectMapper objectMapper;

    @Autowired
    public JobProgressNotifier(final IWebSocketMessageService webSocketMessageService, final ObjectMapper objectMapper) {
        this.webSocketMessageService = webSocketMessageService;
        this.objectMapper = objectMapper;
    }

    /**
     * 推送作业进度/状态变更给提交人。
     *
     * @param job 作业
     */
    public void notifyProgress(final Job job) {
        if (job == null || job.getSubmitterId() == null) {
            return;
        }
        try {
            webSocketMessageService.sendNotificationToUser(
                    job.getSubmitterId(),
                    "作业进度更新",
                    buildContent(job),
                    job.getId(),
                    RELATED_TYPE);
            log.debug("已推送作业进度: jobId={}", job.getJobId());
        } catch (Exception e) {
            // WS 推送失败不影响作业执行主流程
            log.warn("作业进度推送失败: jobId={}, error={}", job.getJobId(), e.toString());
        }
    }

    private String buildContent(final Job job) throws JsonProcessingException {
        final Map<String, Object> content = new LinkedHashMap<>();
        content.put("jobId", job.getJobId());
        final JobStatus status = JobStatus.getByCode(job.getStatus());
        content.put("status", status != null ? status.getApiValue() : null);
        content.put("progress", job.getProgress());
        content.put("resultRef", job.getResultRef());
        content.put("error", job.getError());
        return objectMapper.writeValueAsString(content);
    }
}
