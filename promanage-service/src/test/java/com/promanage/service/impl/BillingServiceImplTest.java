package com.promanage.service.impl;

import com.promanage.common.entity.Organization;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.ILicenseService;
import com.promanage.service.IPermissionService;
import com.promanage.service.dto.request.SubscribeRequest;
import com.promanage.service.dto.response.BillingPlanResponse;
import com.promanage.service.dto.response.OrganizationSubscriptionResponse;
import com.promanage.service.entity.License;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.LicenseMapper;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("BillingServiceImpl 单元测试")
class BillingServiceImplTest {

    private static final Long ORG_ID = 1L;
    private static final Long OPERATOR_ID = 9L;

    @Mock
    private OrganizationMapper organizationMapper;
    @Mock
    private LicenseMapper licenseMapper;
    @Mock
    private ProjectMapper projectMapper;
    @Mock
    private DocumentMapper documentMapper;
    @Mock
    private TaskMapper taskMapper;
    @Mock
    private ILicenseService licenseService;
    @Mock
    private IPermissionService permissionService;

    @InjectMocks
    private BillingServiceImpl billingService;

    private Organization org() {
        final Organization o = new Organization();
        o.setId(ORG_ID);
        o.setSubscriptionPlan("FREE");
        return o;
    }

    private License license(String planType) {
        final License l = new License();
        l.setId(7L);
        l.setOrganizationId(ORG_ID);
        l.setPlanType(planType);
        l.setStatus("ACTIVE");
        l.setCreateTime(LocalDateTime.now());
        return l;
    }

    private void stubOrgAndLicense(String licensePlan) {
        lenient().when(organizationMapper.selectById(ORG_ID)).thenReturn(org());
        lenient().when(licenseMapper.selectList(any())).thenReturn(List.of(license(licensePlan)));
        lenient().when(projectMapper.selectCount(any())).thenReturn(2L);
        lenient().when(projectMapper.selectList(any())).thenReturn(List.of());
    }

    private SubscribeRequest request(String plan, Integer months) {
        final SubscribeRequest r = new SubscribeRequest();
        r.setPlan(plan);
        r.setMonths(months);
        return r;
    }

    @Test
    @DisplayName("listPlans：目录含 4 套餐且与配额 aspect 映射一致（FREE 5/50/100）")
    void shouldReturnAlignedPlanCatalog() {
        final List<BillingPlanResponse> plans = billingService.listPlans();

        assertThat(plans).extracting(BillingPlanResponse::getCode)
                .containsExactly("FREE", "BASIC", "PROFESSIONAL", "ENTERPRISE");
        final BillingPlanResponse free = plans.get(0);
        assertThat(free.getMaxSeats()).isEqualTo(5);
        assertThat(free.getMaxProjects()).isEqualTo(5);
        assertThat(free.getMaxDocuments()).isEqualTo(50);
        assertThat(free.getMaxTasks()).isEqualTo(100);
    }

    @Test
    @DisplayName("subscribe：无效套餐拒绝")
    void shouldRejectUnknownPlan() {
        stubOrgAndLicense("FREE");
        lenient().when(permissionService.isOrganizationAdmin(OPERATOR_ID, ORG_ID)).thenReturn(true);

        assertThatThrownBy(() -> billingService.subscribe(ORG_ID, request("ULTRA", 12), OPERATOR_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无效套餐");
    }

    @Test
    @DisplayName("subscribe：非组织管理员拒绝")
    void shouldRejectNonAdmin() {
        stubOrgAndLicense("FREE");
        when(permissionService.isOrganizationAdmin(OPERATOR_ID, ORG_ID)).thenReturn(false);

        assertThatThrownBy(() -> billingService.subscribe(ORG_ID, request("BASIC", 12), OPERATOR_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权变更订阅");
    }

    @Test
    @DisplayName("subscribe：付费套餐走 activateLicense 同步 planType/seats 并写组织计划")
    void shouldActivateLicenseAndOrgOnPaidPlan() {
        stubOrgAndLicense("FREE");
        when(permissionService.isOrganizationAdmin(OPERATOR_ID, ORG_ID)).thenReturn(true);
        when(licenseService.activateLicense(eq(ORG_ID), any(), eq(OPERATOR_ID)))
                .thenReturn(license("PROFESSIONAL"));

        billingService.subscribe(ORG_ID, request("professional", null), OPERATOR_ID);

        final ArgumentCaptor<com.promanage.service.dto.request.LicenseActivateRequest> captor =
                ArgumentCaptor.forClass(com.promanage.service.dto.request.LicenseActivateRequest.class);
        verify(licenseService).activateLicense(eq(ORG_ID), captor.capture(), eq(OPERATOR_ID));
        assertThat(captor.getValue().getPlanType()).isEqualTo("PROFESSIONAL");
        assertThat(captor.getValue().getSeatsQuota()).isEqualTo(50);
        assertThat(captor.getValue().getValidUntil()).isAfter(LocalDateTime.now());

        final ArgumentCaptor<Organization> orgCaptor = ArgumentCaptor.forClass(Organization.class);
        verify(organizationMapper).updateById(orgCaptor.capture());
        assertThat(orgCaptor.getValue().getSubscriptionPlan()).isEqualTo("PROFESSIONAL");
        assertThat(orgCaptor.getValue().getSubscriptionExpiresAt()).isNotNull();
    }

    @Test
    @DisplayName("subscribe：FREE 降级不调用 activateLicense，License 直接置 FREE")
    void shouldDowngradeWithoutActivation() {
        stubOrgAndLicense("PROFESSIONAL");
        when(permissionService.isOrganizationAdmin(OPERATOR_ID, ORG_ID)).thenReturn(true);

        final OrganizationSubscriptionResponse res = billingService.subscribe(ORG_ID, request("FREE", 1), OPERATOR_ID);

        verify(licenseService, never()).activateLicense(any(), any(), any());
        final ArgumentCaptor<License> licenseCaptor = ArgumentCaptor.forClass(License.class);
        verify(licenseMapper).updateById(licenseCaptor.capture());
        assertThat(licenseCaptor.getValue().getPlanType()).isEqualTo("FREE");
        final ArgumentCaptor<Organization> orgCaptor = ArgumentCaptor.forClass(Organization.class);
        verify(organizationMapper).updateById(orgCaptor.capture());
        assertThat(orgCaptor.getValue().getSubscriptionPlan()).isEqualTo("FREE");
        assertThat(orgCaptor.getValue().getSubscriptionExpiresAt()).isNull();
        // res 的 licensePlanType 读的是 mock selectList 的旧值，断言以 captor 捕获的写入值为准
        assertThat(res.getPlan()).isEqualTo("FREE");
    }
}
