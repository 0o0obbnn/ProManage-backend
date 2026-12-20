package com.promanage.service.impl;

import com.promanage.common.entity.Organization;
import com.promanage.service.entity.UsageSnapshot;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.UsageSnapshotMapper;
import com.promanage.service.mapper.UserEventMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ActiveMetricsScheduler 单元测试")
class ActiveMetricsSchedulerTest {

    @Mock
    private UserEventMapper userEventMapper;

    @Mock
    private OrganizationMapper organizationMapper;

    @Mock
    private UsageSnapshotMapper usageSnapshotMapper;

    @InjectMocks
    private ActiveMetricsScheduler scheduler;

    @Test
    @DisplayName("calculateMetrics 应遍历所有激活组织并写入当日用量快照")
    void calculateMetrics_shouldAggregateAndPersistForAllActiveOrganizations() {
        Organization alpha = organization(10L);
        Organization beta = organization(20L);
        lenient().when(organizationMapper.findByActiveStatus(true)).thenReturn(List.of(alpha, beta));
        lenient().when(userEventMapper.countActiveUsers(any(LocalDateTime.class), eq(10L))).thenReturn(7);
        lenient().when(userEventMapper.countActiveTeams(any(LocalDateTime.class), eq(10L))).thenReturn(3);
        lenient().when(userEventMapper.countActiveUsers(any(LocalDateTime.class), eq(20L))).thenReturn(11);
        lenient().when(userEventMapper.countActiveTeams(any(LocalDateTime.class), eq(20L))).thenReturn(5);

        scheduler.calculateMetrics();

        assertThat(scheduler.getMetricsForOrg(10L))
                .containsEntry("weeklyActiveUsers", 7)
                .containsEntry("weeklyActiveTeams", 3);
        assertThat(scheduler.getMetricsForOrg(20L))
                .containsEntry("weeklyActiveUsers", 11)
                .containsEntry("weeklyActiveTeams", 5);

        ArgumentCaptor<UsageSnapshot> captor = ArgumentCaptor.forClass(UsageSnapshot.class);
        verify(usageSnapshotMapper, times(2)).insert(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(UsageSnapshot::getOrganizationId)
                .containsExactlyInAnyOrder(10L, 20L);
        assertThat(captor.getAllValues())
                .allSatisfy(snapshot -> {
                    assertThat(snapshot.getSnapshotDate()).isEqualTo(LocalDate.now());
                    assertThat(snapshot.getDeleted()).isFalse();
                });
        assertThat(captor.getAllValues())
                .filteredOn(snapshot -> snapshot.getOrganizationId().equals(10L))
                .singleElement()
                .satisfies(snapshot -> assertThat(snapshot.getActiveSeats()).isEqualTo(7));
        assertThat(captor.getAllValues())
                .filteredOn(snapshot -> snapshot.getOrganizationId().equals(20L))
                .singleElement()
                .satisfies(snapshot -> assertThat(snapshot.getActiveSeats()).isEqualTo(11));
    }

    @Test
    @DisplayName("calculateMetrics 当日快照已存在时应更新而不是重复插入")
    void calculateMetrics_shouldUpdateExistingDailySnapshot() {
        Organization alpha = organization(10L);
        UsageSnapshot existing = new UsageSnapshot();
        existing.setId(99L);
        existing.setOrganizationId(10L);
        existing.setSnapshotDate(LocalDate.now());
        existing.setActiveSeats(1);
        existing.setStorageBytes(123L);
        existing.setApiCalls(456L);

        lenient().when(organizationMapper.findByActiveStatus(true)).thenReturn(List.of(alpha));
        lenient().when(userEventMapper.countActiveUsers(any(LocalDateTime.class), eq(10L))).thenReturn(8);
        lenient().when(userEventMapper.countActiveTeams(any(LocalDateTime.class), eq(10L))).thenReturn(4);
        lenient().when(usageSnapshotMapper.selectOne(any())).thenReturn(existing);

        scheduler.calculateMetrics();

        assertThat(existing.getActiveSeats()).isEqualTo(8);
        assertThat(existing.getStorageBytes()).isEqualTo(123L);
        assertThat(existing.getApiCalls()).isEqualTo(456L);
        verify(usageSnapshotMapper).updateById(existing);
        verify(usageSnapshotMapper, never()).insert(any(UsageSnapshot.class));
    }

    private static Organization organization(Long id) {
        Organization organization = new Organization();
        organization.setId(id);
        organization.setIsActive(true);
        organization.setDeleted(false);
        return organization;
    }
}
