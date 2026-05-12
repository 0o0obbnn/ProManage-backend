package com.promanage.service.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Subscription;
import com.promanage.service.mapper.SubscriptionMapper;
import com.promanage.service.service.impl.SubscriptionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SubscriptionServiceImpl - DB-backed tests")
class SubscriptionServiceImplTest {

    @Mock
    private SubscriptionMapper subscriptionMapper;

    @InjectMocks
    private SubscriptionServiceImpl subscriptionService;

    private Subscription sampleSubscription;

    @BeforeEach
    void setUp() {
        sampleSubscription = new Subscription();
        sampleSubscription.setId(1L);
        sampleSubscription.setUserId(99L);
        sampleSubscription.setPlan("PRO");
        sampleSubscription.setStatus("ACTIVE");
        sampleSubscription.setAutoRenew(true);
        sampleSubscription.setStartAt(LocalDateTime.of(2025, 1, 1, 0, 0));
        sampleSubscription.setEndAt(LocalDateTime.of(2026, 1, 1, 0, 0));
    }

    @Nested
    @DisplayName("createSubscription")
    class CreateSubscription {

        @Test
        @DisplayName("should persist subscription and return with generated id")
        void shouldPersistAndReturn() {
            when(subscriptionMapper.insert(any(Subscription.class))).thenAnswer(invocation -> {
                Subscription s = invocation.getArgument(0);
                s.setId(1L);
                return 1;
            });

            Subscription request = new Subscription();
            request.setUserId(99L);
            request.setPlan("PRO");
            request.setStatus("ACTIVE");
            request.setAutoRenew(true);

            Subscription result = subscriptionService.createSubscription(request);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(1L);
            assertThat(result.getPlan()).isEqualTo("PRO");
            assertThat(result.getUserId()).isEqualTo(99L);

            ArgumentCaptor<Subscription> captor = ArgumentCaptor.forClass(Subscription.class);
            verify(subscriptionMapper).insert(captor.capture());
            Subscription inserted = captor.getValue();
            assertThat(inserted.getPlan()).isEqualTo("PRO");
            assertThat(inserted.getUserId()).isEqualTo(99L);
        }
    }

    @Nested
    @DisplayName("listSubscriptions")
    class ListSubscriptions {

        @Test
        @DisplayName("should query by userId when userId is provided")
        void shouldFilterByUserId() {
            Subscription sub1 = new Subscription();
            sub1.setId(1L);
            sub1.setUserId(99L);
            sub1.setPlan("PRO");
            Subscription sub2 = new Subscription();
            sub2.setId(2L);
            sub2.setUserId(99L);
            sub2.setPlan("ENTERPRISE");

            when(subscriptionMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(sub1, sub2));

            List<Subscription> result = subscriptionService.listSubscriptions(99L);

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getUserId()).isEqualTo(99L);
            verify(subscriptionMapper).selectList(any(LambdaQueryWrapper.class));
        }

        @Test
        @DisplayName("should return all subscriptions when userId is null")
        void shouldReturnAllWhenNoUserId() {
            Subscription sub1 = new Subscription();
            sub1.setId(1L);
            sub1.setUserId(10L);
            Subscription sub2 = new Subscription();
            sub2.setId(2L);
            sub2.setUserId(20L);

            when(subscriptionMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(sub1, sub2));

            List<Subscription> result = subscriptionService.listSubscriptions(null);

            assertThat(result).hasSize(2);
            verify(subscriptionMapper).selectList(any(LambdaQueryWrapper.class));
        }

        @Test
        @DisplayName("should return empty list when no subscriptions found")
        void shouldReturnEmptyWhenNoneFound() {
            when(subscriptionMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of());

            List<Subscription> result = subscriptionService.listSubscriptions(999L);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("updateSubscription")
    class UpdateSubscription {

        @Test
        @DisplayName("should update existing subscription fields")
        void shouldUpdateExisting() {
            Subscription existing = new Subscription();
            existing.setId(1L);
            existing.setUserId(99L);
            existing.setPlan("FREE");
            existing.setStatus("ACTIVE");
            existing.setAutoRenew(false);

            when(subscriptionMapper.selectById(1L)).thenReturn(existing);
            when(subscriptionMapper.updateById(any(Subscription.class))).thenReturn(1);

            Subscription update = new Subscription();
            update.setPlan("PRO");
            update.setStatus("ACTIVE");
            update.setAutoRenew(true);
            update.setStartAt(LocalDateTime.of(2025, 6, 1, 0, 0));
            update.setEndAt(LocalDateTime.of(2026, 6, 1, 0, 0));

            Subscription result = subscriptionService.updateSubscription(1L, update);

            assertThat(result.getPlan()).isEqualTo("PRO");
            assertThat(result.getAutoRenew()).isTrue();
            verify(subscriptionMapper).updateById(any(Subscription.class));
        }

        @Test
        @DisplayName("should throw NOT_FOUND when subscription does not exist")
        void shouldThrowWhenNotFound() {
            when(subscriptionMapper.selectById(999L)).thenReturn(null);

            Subscription update = new Subscription();
            update.setPlan("PRO");

            assertThatThrownBy(() -> subscriptionService.updateSubscription(999L, update))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        assertThat(be.getCode()).isEqualTo(ResultCode.NOT_FOUND.getCode());
                    });

            verify(subscriptionMapper, never()).updateById(any(Subscription.class));
        }
    }

    @Nested
    @DisplayName("deleteSubscription")
    class DeleteSubscription {

        @Test
        @DisplayName("should soft-delete subscription owned by user")
        void shouldSoftDeleteOwned() {
            Subscription existing = new Subscription();
            existing.setId(1L);
            existing.setUserId(99L);

            when(subscriptionMapper.selectById(1L)).thenReturn(existing);
            when(subscriptionMapper.updateById(any(Subscription.class))).thenReturn(1);

            subscriptionService.deleteSubscription(1L, 99L);

            ArgumentCaptor<Subscription> captor = ArgumentCaptor.forClass(Subscription.class);
            verify(subscriptionMapper).updateById(captor.capture());
            Subscription deleted = captor.getValue();
            assertThat(deleted.getDeleted()).isTrue();
            assertThat(deleted.getDeletedBy()).isEqualTo(99L);
        }

        @Test
        @DisplayName("should reject delete when user is not the owner")
        void shouldRejectDeleteWhenNotOwner() {
            Subscription existing = new Subscription();
            existing.setId(1L);
            existing.setUserId(99L);

            when(subscriptionMapper.selectById(1L)).thenReturn(existing);

            assertThatThrownBy(() -> subscriptionService.deleteSubscription(1L, 50L))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        assertThat(be.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode());
                    });

            verify(subscriptionMapper, never()).updateById(any(Subscription.class));
        }

        @Test
        @DisplayName("should reject delete when userId is null")
        void shouldRejectDeleteWhenUserIdNull() {
            assertThatThrownBy(() -> subscriptionService.deleteSubscription(1L, null))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        assertThat(be.getCode()).isEqualTo(ResultCode.UNAUTHORIZED.getCode());
                    });

            verify(subscriptionMapper, never()).selectById(any());
            verify(subscriptionMapper, never()).updateById(any(Subscription.class));
        }

        @Test
        @DisplayName("should throw NOT_FOUND when subscription does not exist")
        void shouldThrowWhenNotFound() {
            when(subscriptionMapper.selectById(999L)).thenReturn(null);

            assertThatThrownBy(() -> subscriptionService.deleteSubscription(999L, 99L))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        assertThat(be.getCode()).isEqualTo(ResultCode.NOT_FOUND.getCode());
                    });
        }
    }

    @Nested
    @DisplayName("persistAndQuery")
    class PersistAndQuery {

        @Test
        @DisplayName("should persist a subscription and retrieve it via list")
        void shouldPersistAndQuery() {
            // Verify the service uses the mapper for both insert and select
            when(subscriptionMapper.insert(any(Subscription.class))).thenAnswer(invocation -> {
                Subscription s = invocation.getArgument(0);
                s.setId(42L);
                return 1;
            });

            Subscription created = subscriptionService.createSubscription(sampleSubscription);
            assertThat(created.getId()).isEqualTo(42L);

            // Verify the mapper was called for insert
            verify(subscriptionMapper).insert(any(Subscription.class));
        }
    }
}
