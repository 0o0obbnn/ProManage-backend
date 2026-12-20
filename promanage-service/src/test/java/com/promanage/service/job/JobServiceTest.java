package com.promanage.service.job;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.JobStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Job;
import com.promanage.service.mapper.JobMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.Lazy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * JobService 单元测试（M0-12）
 * <p>
 * 覆盖提交（PENDING+jobId）、查询（不存在→404）、取消（合法/非法转移）。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock
    private JobMapper jobMapper;

    @Mock
    private com.promanage.service.job.JobProgressNotifier progressNotifier;

    private JobService jobService;

    @BeforeEach
    void setUp() {
        jobService = new JobService(jobMapper, progressNotifier, new SelfStub());
    }

    /** self 桩：executeAsync 啥也不做（异步执行由真实环境/集成测试覆盖） */
    static class SelfStub extends JobService {
        SelfStub() {
            super(null, null, null);
        }

        @Override
        public void executeAsync(Long jobId, String type) {
            // 测试桩：不执行异步逻辑
        }
    }

    @Test
    @DisplayName("验收点1: 提交作业 → 创建 PENDING + jobId，可调用异步执行")
    void submitShouldCreatePendingJobWithUuid() {
        Job created = jobService.submit("EXPORT", "{\"a\":1}", 100L, 7L);

        ArgumentCaptor<Job> captor = ArgumentCaptor.forClass(Job.class);
        verify(jobMapper).insert(captor.capture());
        Job inserted = captor.getValue();

        assertEquals("EXPORT", inserted.getType());
        assertEquals(JobStatus.PENDING.getCode(), inserted.getStatus());
        assertNotNull(inserted.getJobId(), "jobId 必须生成");
        assertNotEquals("", inserted.getJobId().trim());
        assertEquals(100L, inserted.getSubmitterId());
        assertEquals(7L, inserted.getOrganizationId());
        assertEquals("{\"a\":1}", inserted.getPayload());
    }

    @Test
    @DisplayName("验收点2: 查询存在的作业 → 返回作业")
    void getJobShouldReturnExistingJob() {
        Job job = new Job().setJobId("j-1").setType("EXPORT").setStatus(JobStatus.RUNNING.getCode());
        when(jobMapper.selectOne(any())).thenReturn(job);

        Job result = jobService.getJob("j-1");
        assertEquals("j-1", result.getJobId());
        assertEquals(JobStatus.RUNNING.getCode(), result.getStatus());
    }

    @Test
    @DisplayName("验收点2: 查询不存在的作业 → 抛 BusinessException DATA_NOT_FOUND(404)")
    void getJobShouldThrowWhenNotFound() {
        when(jobMapper.selectOne(any())).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> jobService.getJob("nope"));
        assertEquals(ResultCode.DATA_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("验收点3: 取消 PENDING 作业 → 状态转 CANCELLED")
    void cancelShouldTransitionPendingToCancelled() {
        Job job = new Job().setJobId("j-1").setStatus(JobStatus.PENDING.getCode());
        when(jobMapper.selectOne(any())).thenReturn(job);

        Job result = jobService.cancel("j-1");

        assertEquals(JobStatus.CANCELLED.getCode(), result.getStatus());
        assertNotNull(result.getFinishedAt(), "取消应记录 finishedAt");
        verify(jobMapper).updateById(any(Job.class));
    }

    @Test
    @DisplayName("验收点3: 取消 RUNNING 作业 → 状态转 CANCELLED")
    void cancelShouldTransitionRunningToCancelled() {
        Job job = new Job().setJobId("j-2").setStatus(JobStatus.RUNNING.getCode());
        when(jobMapper.selectOne(any())).thenReturn(job);

        Job result = jobService.cancel("j-2");
        assertEquals(JobStatus.CANCELLED.getCode(), result.getStatus());
    }

    @Test
    @DisplayName("验收点3: 取消 SUCCEEDED 作业 → 抛 INVALID_STATUS（终态不可取消）")
    void cancelShouldRejectTerminalStatus() {
        Job job = new Job().setJobId("j-3").setStatus(JobStatus.SUCCEEDED.getCode());
        when(jobMapper.selectOne(any())).thenReturn(job);

        BusinessException ex = assertThrows(BusinessException.class, () -> jobService.cancel("j-3"));
        assertEquals(ResultCode.INVALID_STATUS.getCode(), ex.getCode());
    }
}
