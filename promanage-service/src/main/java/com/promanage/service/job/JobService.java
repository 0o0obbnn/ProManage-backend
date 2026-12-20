package com.promanage.service.job;

import com.promanage.common.enums.JobStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.domain.ResultCode;
import com.promanage.service.entity.Job;
import com.promanage.service.mapper.JobMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 作业服务（ADR0006）
 * <p>
 * 提供作业的提交（创建 PENDING + 异步执行）、查询、取消（状态机校验）。
 * 治理版作业类型有限（占位/轻量）；引擎类作业留转型期。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Service
public class JobService {

    private final JobMapper jobMapper;
    private final JobProgressNotifier progressNotifier;

    /**
     * 自注入以使 {@link #executeAsync} 的 {@code @Async} 在同类内调用生效。
     * Spring AOP 异步要求代理对象调用，故用 @Lazy 自注入避免循环依赖。
     */
    private final JobService self;

    @Autowired
    public JobService(final JobMapper jobMapper, final JobProgressNotifier progressNotifier, @Lazy final JobService self) {
        this.jobMapper = jobMapper;
        this.progressNotifier = progressNotifier;
        this.self = self;
    }

    /**
     * 提交作业：创建 PENDING 记录，异步执行，返回 jobId。
     *
     * @param type           作业类型
     * @param payload        入参（JSON）
     * @param submitterId    提交人
     * @param organizationId 租户
     * @return 创建的作业
     */
    @Transactional(rollbackFor = Exception.class)
    public Job submit(final String type, final String payload, final Long submitterId, final Long organizationId) {
        final Job job = new Job()
                .setJobId(UUID.randomUUID().toString())
                .setType(type)
                .setStatus(JobStatus.PENDING.getCode())
                .setPayload(payload)
                .setProgress(java.math.BigDecimal.ZERO)
                .setSubmitterId(submitterId)
                .setOrganizationId(organizationId != null ? organizationId : 1L)
                .setCreatedAt(LocalDateTime.now())
                .setUpdatedAt(LocalDateTime.now());
        jobMapper.insert(job);
        log.info("作业已提交: jobId={}, type={}, submitter={}", job.getJobId(), type, submitterId);
        // 异步触发执行（治理期示范作业）
        self.executeAsync(job.getId(), type);
        return job;
    }

    /**
     * 异步执行作业（治理期示范：NoopJobHandler，立即 RUNNING→SUCCEEDED）。
     * 真实作业类型在转型期通过作业处理器注册扩展。
     *
     * @param jobId 数据库主键 ID（非对外 UUID）
     * @param type  作业类型
     */
    @Async
    public void executeAsync(final Long jobId, String type) {
        final Job job = jobMapper.selectById(jobId);
        if (job == null) {
            log.warn("异步执行找不到作业: id={}", jobId);
            return;
        }
        try {
            transition(job, JobStatus.RUNNING);
            job.setStartedAt(LocalDateTime.now());
            jobMapper.updateById(job);
            // 示范：直接成功（真实作业在此执行业务逻辑）
            job.setProgress(java.math.BigDecimal.ONE);
            job.setResultRef("{\"demo\":true}");
            transition(job, JobStatus.SUCCEEDED);
            job.setFinishedAt(LocalDateTime.now());
            jobMapper.updateById(job);
            log.info("作业执行成功: jobId={}", job.getJobId());
        } catch (Exception e) {
            log.error("作业执行失败: jobId={}", job.getJobId(), e);
            job.setError(e.getMessage());
            transition(job, JobStatus.FAILED);
            job.setFinishedAt(LocalDateTime.now());
            jobMapper.updateById(job);
        }
    }

    /**
     * 查询作业状态。
     *
     * @param jobId 对外 UUID
     * @return 作业（不存在抛 BusinessException NOT_FOUND）
     */
    public Job getJob(final String jobId) {
        final Job job = jobMapper.selectOne(new LambdaQueryWrapper<Job>().eq(Job::getJobId, jobId));
        if (job == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "作业不存在: " + jobId);
        }
        return job;
    }

    /**
     * 取消作业（PENDING/RUNNING → CANCELLED，非法转移抛异常）。
     *
     * @param jobId 对外 UUID
     * @return 取消后的作业
     */
    @Transactional(rollbackFor = Exception.class)
    public Job cancel(final String jobId) {
        final Job job = getJob(jobId);
        final JobStatus current = JobStatus.getByCode(job.getStatus());
        if (current == null) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "作业状态未知");
        }
        current.assertTransitionTo(JobStatus.CANCELLED);
        job.setStatus(JobStatus.CANCELLED.getCode());
        job.setFinishedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        jobMapper.updateById(job);
        progressNotifier.notifyProgress(job);
        log.info("作业已取消: jobId={}", job.getJobId());
        return job;
    }

    /**
     * 校验并执行状态转移（更新 status + updatedAt，并推送进度）。
     */
    private void transition(final Job job, final JobStatus target) {
        final JobStatus current = JobStatus.getByCode(job.getStatus());
        if (current == null) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "作业状态未知");
        }
        current.assertTransitionTo(target);
        job.setStatus(target.getCode());
        job.setUpdatedAt(LocalDateTime.now());
        progressNotifier.notifyProgress(job);
    }
}
