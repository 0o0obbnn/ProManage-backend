package com.promanage.service;

import com.promanage.service.dto.request.LicenseActivateRequest;
import com.promanage.service.dto.request.LicenseRenewRequest;
import com.promanage.service.dto.response.LicenseOverviewResponse;
import com.promanage.service.entity.License;

/**
 * 许可证服务
 */
public interface ILicenseService {

    /**
     * 获取组织许可证概览
     */
    LicenseOverviewResponse getOverview(Long organizationId);

    /**
     * 激活许可证
     */
    License activateLicense(Long organizationId, LicenseActivateRequest request, Long operatorId);

    /**
     * 续期许可证
     */
    License renewLicense(Long organizationId, LicenseRenewRequest request, Long operatorId);

    /**
     * 收回许可证
     */
    License revokeLicense(Long organizationId, Long operatorId);

    /**
     * 校验组织是否允许新增席位
     */
    void assertSeatQuotaAvailable(Long organizationId);

    /**
     * 确保组织存在试用许可证（若不存在则初始化）
     */
    License ensureTrialLicense(Long organizationId, Long operatorId);
}
