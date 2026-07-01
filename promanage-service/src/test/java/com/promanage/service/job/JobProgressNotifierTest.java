package com.promanage.service.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.enums.JobStatus;
import com.promanage.service.IWebSocketMessageService;
import com.promanage.service.entity.Job;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * JobProgressNotifier 单元测试（M0-13）
 * <p>
 * 验证作业进度变更触发 WS 推送（mock IWebSocketMessageService 断言调用）、
 * 复用现有 WS 栈（未新建并行 WS）、推送内容携带 jobId/status/progress。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class JobProgressNotifierTest {

    @Mock
    private IWebSocketMessageService webSocketMessageService;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @InjectMocks
    private JobProgressNotifier notifier;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        notifier = new JobProgressNotifier(webSocketMessageService, objectMapper);
    }

    @Test
    @DisplayName("验收点1: 作业状态变更触发 WS 推送（断言调用 sendNotificationToUser）")
    void statusChangeShouldTriggerWsPush() throws Exception {
        Job job = new Job()
                .setId(42L)
                .setJobId("job-abc")
                .setStatus(JobStatus.RUNNING.getCode())
                .setSubmitterId(100L)
                .setProgress(java.math.BigDecimal.ZERO);

        notifier.notifyProgress(job);

        ArgumentCaptor<Long> userCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> relatedIdCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> relatedTypeCaptor = ArgumentCaptor.forClass(String.class);
        verify(webSocketMessageService).sendNotificationToUser(
                userCaptor.capture(), org.mockito.ArgumentMatchers.anyString(),
                contentCaptor.capture(), relatedIdCaptor.capture(), relatedTypeCaptor.capture());

        assertEquals(100L, userCaptor.getValue(), "应推送给提交人");
        assertEquals(42L, relatedIdCaptor.getValue(), "relatedId 应为作业主键");
        assertEquals(JobProgressNotifier.RELATED_TYPE, relatedTypeCaptor.getValue(), "relatedType 应为 job");

        // content 是 JSON，含 jobId/status/progress
        JsonNode node = objectMapper.readTree(contentCaptor.getValue());
        assertEquals("job-abc", node.get("jobId").asText());
        assertEquals("RUNNING", node.get("status").asText());
        assertTrue(node.has("progress"));
    }

    @Test
    @DisplayName("验收点2: 进度更新推送携带 progress")
    void progressUpdateShouldPushProgressValue() throws Exception {
        Job job = new Job()
                .setId(1L)
                .setJobId("j-1")
                .setStatus(JobStatus.RUNNING.getCode())
                .setSubmitterId(5L)
                .setProgress(new java.math.BigDecimal("0.6"));

        notifier.notifyProgress(job);

        ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
        verify(webSocketMessageService).sendNotificationToUser(
                org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString(),
                contentCaptor.capture(), org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyString());

        JsonNode node = objectMapper.readTree(contentCaptor.getValue());
        assertEquals(0.6, node.get("progress").asDouble(), 0.001, "progress 应为 0.6");
    }

    @Test
    @DisplayName("submitterId 为 null 时不推送")
    void shouldNotPushWhenSubmitterIsNull() {
        Job job = new Job().setJobId("j").setStatus(JobStatus.PENDING.getCode()).setSubmitterId(null);

        notifier.notifyProgress(job);

        verify(webSocketMessageService, never()).sendNotificationToUser(
                org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("验收点3: WS 推送失败不影响主流程（异常被吞）")
    void wsPushFailureShouldNotPropagate() {
        Job job = new Job().setJobId("j").setStatus(JobStatus.PENDING.getCode()).setSubmitterId(1L).setId(1L);
        org.mockito.Mockito.doThrow(new RuntimeException("WS down"))
                .when(webSocketMessageService)
                .sendNotificationToUser(org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString());

        // 不应抛异常（推送失败不影响作业执行）
        notifier.notifyProgress(job);
    }
}
