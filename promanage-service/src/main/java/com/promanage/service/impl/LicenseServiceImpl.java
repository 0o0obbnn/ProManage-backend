package com.promanage.service.impl;

import java.util.Locale;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.Organization;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.ILicenseService;
import com.promanage.service.dto.request.LicenseActivateRequest;
import com.promanage.service.dto.request.LicenseRenewRequest;
import com.promanage.service.dto.response.LicenseOverviewResponse;
import com.promanage.service.entity.License;
import com.promanage.service.entity.UsageSnapshot;
import com.promanage.service.mapper.LicenseMapper;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.UsageSnapshotMapper;
import com.promanage.service.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 许可证与配额服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LicenseServiceImpl implements ILicenseService {

    static final String STATUS_TRIAL = "TRIAL";
    static final String STATUS_ACTIVE = "ACTIVE";
    static final String STATUS_EXPIRED = "EXPIRED";
    static final String STATUS_REVOKED = "REVOKED";

    private static final String DEFAULT_PLAN = "FREE";
    private static final int DEFAULT_TRIAL_DAYS = 14;
    private static final int DEFAULT_TRIAL_SEATS_QUOTA = 5;

    private final LicenseMapper licenseMapper;
    private final UsageSnapshotMapper usageSnapshotMapper;
    private final OrganizationMapper organizationMapper;
    private final UserMapper userMapper;

    @Override
    @Transactional(readOnly = true)
    public LicenseOverviewResponse getOverview(final Long organizationId) {
        validateOrganizationId(organizationId);
        loadOrganization(organizationId);

        License license = getLatestLicense(organizationId);
        if (license == null) {
            license = ensureTrialLicense(organizationId, null);
        } else {
            refreshStatusIfNeeded(license);
        }

        final UsageSnapshot snapshot = captureTodayUsageSnapshot(organizationId, null);
        final int activeSeats = snapshot.getActiveSeats() == null ? 0 : snapshot.getActiveSeats();
        final int seatsQuota = license.getSeatsQuota() == null ? 0 : license.getSeatsQuota();
        final double ratio = seatsQuota <= 0 ? 1D : ((double) activeSeats / seatsQuota);

        return LicenseOverviewResponse.builder()
                .organizationId(organizationId)
                .planType(license.getPlanType())
                .status(license.getStatus())
                .seatsQuota(seatsQuota)
                .activeSeats(activeSeats)
                .seatUsageRatio(ratio)
                .quotaExceeded(activeSeats >= seatsQuota)
                .validUntil(license.getValidUntil())
                .trialStartAt(license.getTrialStartAt())
                .trialEndAt(license.getTrialEndAt())
                .snapshotDate(snapshot.getSnapshotDate())
                .storageBytes(snapshot.getStorageBytes())
                .apiCalls(snapshot.getApiCalls())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public License activateLicense(final Long organizationId, final LicenseActivateRequest request, final Long operatorId) {
        validateOrganizationId(organizationId);
        loadOrganization(organizationId);
        validateActivateRequest(request);

        License license = getLatestLicense(organizationId);
        if (license == null) {
            license = new License();
            license.setOrganizationId(organizationId);
            license.setDeleted(false);
        }

        license.setPlanType(request.getPlanType().trim().toUpperCase(Locale.ROOT));
        license.setSeatsQuota(request.getSeatsQuota());
        license.setValidUntil(request.getValidUntil());
        license.setStatus(STATUS_ACTIVE);
        if (license.getTrialStartAt() == null) {
            license.setTrialStartAt(LocalDateTime.now());
        }
        if (license.getTrialEndAt() == null) {
            license.setTrialEndAt(LocalDateTime.now().plusDays(DEFAULT_TRIAL_DAYS));
        }
        license.setUpdaterId(operatorId);

        persist(license, operatorId);
        log.info("激活许可证成功, organizationId={}, licenseId={}", organizationId, license.getId());
        return license;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public License renewLicense(final Long organizationId, final LicenseRenewRequest request, final Long operatorId) {
        validateOrganizationId(organizationId);
        loadOrganization(organizationId);
        validateRenewRequest(request);

        final License license = getLatestLicense(organizationId);
        if (license == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "许可证不存在，无法续期");
        }

        refreshStatusIfNeeded(license);
        if (STATUS_REVOKED.equals(license.getStatus())) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "许可证已收回，不能直接续期");
        }

        if (StringUtils.isNotBlank(request.getPlanType())) {
            license.setPlanType(request.getPlanType().trim().toUpperCase(Locale.ROOT));
        }
        if (request.getSeatsQuota() != null) {
            license.setSeatsQuota(request.getSeatsQuota());
        }
        license.setValidUntil(request.getValidUntil());
        license.setStatus(STATUS_ACTIVE);
        license.setUpdaterId(operatorId);

        licenseMapper.updateById(license);
        log.info("续期许可证成功, organizationId={}, licenseId={}", organizationId, license.getId());
        return license;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public License revokeLicense(final Long organizationId, final Long operatorId) {
        validateOrganizationId(organizationId);
        loadOrganization(organizationId);

        final License license = getLatestLicense(organizationId);
        if (license == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "许可证不存在");
        }
        if (STATUS_REVOKED.equals(license.getStatus())) {
            return license;
        }

        license.setStatus(STATUS_REVOKED);
        license.setUpdaterId(operatorId);
        licenseMapper.updateById(license);
        log.info("收回许可证成功, organizationId={}, licenseId={}", organizationId, license.getId());
        return license;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assertSeatQuotaAvailable(final Long organizationId) {
        validateOrganizationId(organizationId);
        loadOrganization(organizationId);

        License license = getLatestLicense(organizationId);
        if (license == null) {
            license = ensureTrialLicense(organizationId, null);
        } else {
            refreshStatusIfNeeded(license);
        }

        if (!STATUS_ACTIVE.equals(license.getStatus()) && !STATUS_TRIAL.equals(license.getStatus())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "组织许可证状态不可用: " + license.getStatus());
        }

        final int seatsQuota = license.getSeatsQuota() == null ? 0 : license.getSeatsQuota();
        final long activeSeats = countActiveSeats(organizationId);
        if (activeSeats >= seatsQuota) {
            throw new BusinessException(ResultCode.FORBIDDEN,
                    "组织席位已达上限: " + activeSeats + "/" + seatsQuota);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public License ensureTrialLicense(final Long organizationId, final Long operatorId) {
        validateOrganizationId(organizationId);
        loadOrganization(organizationId);

        final License license = getLatestLicense(organizationId);
        if (license != null) {
            refreshStatusIfNeeded(license);
            return license;
        }

        final LocalDateTime now = LocalDateTime.now();
        final License trial = new License();
        trial.setOrganizationId(organizationId);
        trial.setPlanType(DEFAULT_PLAN);
        trial.setSeatsQuota(DEFAULT_TRIAL_SEATS_QUOTA);
        trial.setStatus(STATUS_TRIAL);
        trial.setTrialStartAt(now);
        trial.setTrialEndAt(now.plusDays(DEFAULT_TRIAL_DAYS));
        trial.setValidUntil(now.plusDays(DEFAULT_TRIAL_DAYS));
        trial.setCreatorId(operatorId);
        trial.setUpdaterId(operatorId);
        trial.setDeleted(false);
        licenseMapper.insert(trial);
        log.info("初始化试用许可证成功, organizationId={}, licenseId={}", organizationId, trial.getId());
        return trial;
    }

    private UsageSnapshot captureTodayUsageSnapshot(final Long organizationId, final Long operatorId) {
        final LocalDate today = LocalDate.now();
        final LambdaQueryWrapper<UsageSnapshot> wrapper = new LambdaQueryWrapper<UsageSnapshot>()
                .eq(UsageSnapshot::getOrganizationId, organizationId)
                .eq(UsageSnapshot::getSnapshotDate, today)
                .orderByDesc(UsageSnapshot::getId)
                .last("LIMIT 1");
        UsageSnapshot snapshot = usageSnapshotMapper.selectOne(wrapper);

        final int activeSeats = (int) countActiveSeats(organizationId);
        if (snapshot == null) {
            snapshot = new UsageSnapshot();
            snapshot.setOrganizationId(organizationId);
            snapshot.setSnapshotDate(today);
            snapshot.setActiveSeats(activeSeats);
            snapshot.setStorageBytes(0L);
            snapshot.setApiCalls(0L);
            snapshot.setCreatorId(operatorId);
            snapshot.setUpdaterId(operatorId);
            snapshot.setDeleted(false);
            usageSnapshotMapper.insert(snapshot);
            return snapshot;
        }

        snapshot.setActiveSeats(activeSeats);
        snapshot.setUpdaterId(operatorId);
        usageSnapshotMapper.updateById(snapshot);
        return snapshot;
    }

    private void refreshStatusIfNeeded(final License license) {
        final LocalDateTime now = LocalDateTime.now();
        final String status = license.getStatus();

        if (STATUS_REVOKED.equals(status)) {
            return;
        }
        if (STATUS_TRIAL.equals(status)) {
            final LocalDateTime trialEnd = license.getTrialEndAt();
            if (trialEnd != null && trialEnd.isBefore(now)) {
                license.setStatus(STATUS_EXPIRED);
                licenseMapper.updateById(license);
            }
            return;
        }
        if (STATUS_ACTIVE.equals(status)) {
            final LocalDateTime validUntil = license.getValidUntil();
            if (validUntil != null && validUntil.isBefore(now)) {
                license.setStatus(STATUS_EXPIRED);
                licenseMapper.updateById(license);
            }
        }
    }

    private License getLatestLicense(final Long organizationId) {
        final LambdaQueryWrapper<License> wrapper = new LambdaQueryWrapper<License>()
                .eq(License::getOrganizationId, organizationId)
                .eq(License::getDeleted, false)
                .orderByDesc(License::getId)
                .last("LIMIT 1");
        return licenseMapper.selectOne(wrapper);
    }

    private long countActiveSeats(final Long organizationId) {
        final LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .eq(User::getOrganizationId, organizationId)
                .and(w -> w.isNull(User::getDeleted).or().eq(User::getDeleted, false));
        return userMapper.selectCount(wrapper);
    }

    private void validateOrganizationId(final Long organizationId) {
        if (organizationId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "organizationId不能为空");
        }
    }

    private void validateActivateRequest(final LicenseActivateRequest request) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "激活请求不能为空");
        }
        if (request.getValidUntil() == null || !request.getValidUntil().isAfter(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "validUntil必须晚于当前时间");
        }
    }

    private void validateRenewRequest(final LicenseRenewRequest request) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "续期请求不能为空");
        }
        if (request.getValidUntil() == null || !request.getValidUntil().isAfter(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "validUntil必须晚于当前时间");
        }
    }

    private Organization loadOrganization(final Long organizationId) {
        final Organization organization = organizationMapper.selectById(organizationId);
        if (organization == null || organization.getDeleted()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "组织不存在");
        }
        return organization;
    }

    private void persist(final License license, final Long operatorId) {
        if (license.getId() == null) {
            license.setCreatorId(operatorId);
            licenseMapper.insert(license);
            return;
        }
        licenseMapper.updateById(license);
    }
}
