package com.promanage.service.impl;

import com.promanage.common.entity.Organization;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.LicenseActivateRequest;
import com.promanage.service.dto.request.LicenseRenewRequest;
import com.promanage.service.entity.License;
import com.promanage.service.mapper.LicenseMapper;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.UsageSnapshotMapper;
import com.promanage.service.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LicenseServiceImpl 单元测试")
class LicenseServiceImplTest {

    @Mock
    private LicenseMapper licenseMapper;

    @Mock
    private UsageSnapshotMapper usageSnapshotMapper;

    @Mock
    private OrganizationMapper organizationMapper;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private LicenseServiceImpl licenseService;

    @BeforeEach
    void setUp() {
        Organization organization = new Organization();
        organization.setId(1L);
        organization.setDeleted(false);
        when(organizationMapper.selectById(1L)).thenReturn(organization);
    }

    @Test
    @DisplayName("配额已满时应阻止新增席位")
    void shouldBlockWhenSeatQuotaExceeded() {
        License license = new License();
        license.setId(10L);
        license.setOrganizationId(1L);
        license.setStatus(LicenseServiceImpl.STATUS_ACTIVE);
        license.setSeatsQuota(2);
        license.setDeleted(false);

        when(licenseMapper.selectOne(any())).thenReturn(license);
        when(userMapper.selectCount(any())).thenReturn(2L);

        assertThatThrownBy(() -> licenseService.assertSeatQuotaAvailable(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("席位已达上限");
    }

    @Test
    @DisplayName("激活许可证应更新状态和配额")
    void shouldActivateLicense() {
        License license = new License();
        license.setId(11L);
        license.setOrganizationId(1L);
        license.setStatus(LicenseServiceImpl.STATUS_TRIAL);
        license.setSeatsQuota(5);
        license.setDeleted(false);

        when(licenseMapper.selectOne(any())).thenReturn(license);

        LicenseActivateRequest request = new LicenseActivateRequest();
        request.setPlanType("PRO");
        request.setSeatsQuota(20);
        request.setValidUntil(LocalDateTime.now().plusDays(30));

        License updated = licenseService.activateLicense(1L, request, 99L);

        assertThat(updated.getStatus()).isEqualTo(LicenseServiceImpl.STATUS_ACTIVE);
        assertThat(updated.getPlanType()).isEqualTo("PRO");
        assertThat(updated.getSeatsQuota()).isEqualTo(20);
        verify(licenseMapper).updateById(license);
    }

    @Test
    @DisplayName("续期应将过期许可证恢复为ACTIVE")
    void shouldRenewExpiredLicense() {
        License license = new License();
        license.setId(12L);
        license.setOrganizationId(1L);
        license.setStatus(LicenseServiceImpl.STATUS_EXPIRED);
        license.setSeatsQuota(5);
        license.setDeleted(false);

        when(licenseMapper.selectOne(any())).thenReturn(license);

        LicenseRenewRequest request = new LicenseRenewRequest();
        request.setValidUntil(LocalDateTime.now().plusDays(45));
        request.setSeatsQuota(10);
        request.setPlanType("ENTERPRISE");

        License updated = licenseService.renewLicense(1L, request, 88L);

        assertThat(updated.getStatus()).isEqualTo(LicenseServiceImpl.STATUS_ACTIVE);
        assertThat(updated.getSeatsQuota()).isEqualTo(10);
        assertThat(updated.getPlanType()).isEqualTo("ENTERPRISE");
        verify(licenseMapper).updateById(license);
    }

    @Test
    @DisplayName("无许可证时应初始化试用许可证")
    void shouldCreateTrialLicenseWhenMissing() {
        when(licenseMapper.selectOne(any())).thenReturn(null);
        when(userMapper.selectCount(any())).thenReturn(0L);
        doAnswer(invocation -> {
            License inserted = invocation.getArgument(0);
            inserted.setId(100L);
            return 1;
        }).when(licenseMapper).insert(any(License.class));

        licenseService.assertSeatQuotaAvailable(1L);

        ArgumentCaptor<License> captor = ArgumentCaptor.forClass(License.class);
        verify(licenseMapper).insert(captor.capture());
        License inserted = captor.getValue();
        assertThat(inserted.getStatus()).isEqualTo(LicenseServiceImpl.STATUS_TRIAL);
        assertThat(inserted.getSeatsQuota()).isGreaterThan(0);
    }
}
