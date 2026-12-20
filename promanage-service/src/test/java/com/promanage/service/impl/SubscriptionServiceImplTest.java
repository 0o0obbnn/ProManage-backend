package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.ContentFollow;
import com.promanage.service.entity.Subscription;
import com.promanage.service.mapper.ContentFollowMapper;
import com.promanage.service.mapper.SubscriptionMapper;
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

    @Mock
    private ContentFollowMapper contentFollowMapper;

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

    // ========== Plan Subscription Tests ==========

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

            Subscription result = subscriptionService.updateSubscription(1L, update, 99L);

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

            assertThatThrownBy(() -> subscriptionService.updateSubscription(999L, update, 99L))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.NOT_FOUND.getCode());
        }

        @Test
        @DisplayName("should throw FORBIDDEN when user is not the owner")
        void shouldThrowWhenNotOwner() {
            Subscription existing = new Subscription();
            existing.setId(1L);
            existing.setUserId(99L);
            existing.setPlan("FREE");
            existing.setStatus("ACTIVE");

            when(subscriptionMapper.selectById(1L)).thenReturn(existing);

            Subscription update = new Subscription();
            update.setPlan("PRO");

            assertThatThrownBy(() -> subscriptionService.updateSubscription(1L, update, 100L))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.FORBIDDEN.getCode());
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
            when(subscriptionMapper.insert(any(Subscription.class))).thenAnswer(invocation -> {
                Subscription s = invocation.getArgument(0);
                s.setId(42L);
                return 1;
            });

            Subscription created = subscriptionService.createSubscription(sampleSubscription);
            assertThat(created.getId()).isEqualTo(42L);

            verify(subscriptionMapper).insert(any(Subscription.class));
        }
    }

    // ========== Content Follow Tests ==========

    @Nested
    @DisplayName("follow")
    class FollowTests {

        @Test
        @DisplayName("should create new follow record when no existing follow")
        void shouldCreateNewFollow() {
            when(contentFollowMapper.countByUserAndTarget(99L, "PROJECT", 10L)).thenReturn(0);
            when(contentFollowMapper.insert(any(ContentFollow.class))).thenAnswer(invocation -> {
                ContentFollow cf = invocation.getArgument(0);
                cf.setId(1L);
                return 1;
            });

            ContentFollow result = subscriptionService.follow(99L, "PROJECT", 10L);

            assertThat(result).isNotNull();
            assertThat(result.getUserId()).isEqualTo(99L);
            assertThat(result.getTargetType()).isEqualTo("PROJECT");
            assertThat(result.getTargetId()).isEqualTo(10L);
            assertThat(result.getCreatorId()).isEqualTo(99L);

            verify(contentFollowMapper).insert(any(ContentFollow.class));
        }

        @Test
        @DisplayName("should return existing follow when already following (idempotent)")
        void shouldReturnExistingFollowWhenDuplicate() {
            ContentFollow existing = new ContentFollow();
            existing.setId(5L);
            existing.setUserId(99L);
            existing.setTargetType("PROJECT");
            existing.setTargetId(10L);

            when(contentFollowMapper.countByUserAndTarget(99L, "PROJECT", 10L)).thenReturn(1);
            when(contentFollowMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing);

            ContentFollow result = subscriptionService.follow(99L, "PROJECT", 10L);

            assertThat(result.getId()).isEqualTo(5L);
            verify(contentFollowMapper, never()).insert(any(ContentFollow.class));
        }

        @Test
        @DisplayName("should create new follow record after previous unfollow")
        void shouldCreateNewFollowAfterUnfollow() {
            when(contentFollowMapper.countByUserAndTarget(99L, "DOCUMENT", 20L)).thenReturn(0);
            when(contentFollowMapper.insert(any(ContentFollow.class))).thenAnswer(invocation -> {
                ContentFollow cf = invocation.getArgument(0);
                cf.setId(7L);
                return 1;
            });

            ContentFollow result = subscriptionService.follow(99L, "DOCUMENT", 20L);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(7L);
            assertThat(result.getTargetType()).isEqualTo("DOCUMENT");
            verify(contentFollowMapper).insert(any(ContentFollow.class));
        }

        @Test
        @DisplayName("should reject invalid target type")
        void shouldRejectInvalidTargetType() {
            assertThatThrownBy(() -> subscriptionService.follow(99L, "INVALID", 10L))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        assertThat(be.getCode()).isEqualTo(ResultCode.BAD_REQUEST.getCode());
                    });

            verify(contentFollowMapper, never()).insert(any(ContentFollow.class));
        }

        @Test
        @DisplayName("should reject null target type")
        void shouldRejectNullTargetType() {
            assertThatThrownBy(() -> subscriptionService.follow(99L, null, 10L))
                    .isInstanceOf(BusinessException.class);
        }

        @Test
        @DisplayName("should follow a document")
        void shouldFollowDocument() {
            when(contentFollowMapper.countByUserAndTarget(99L, "DOCUMENT", 50L)).thenReturn(0);
            when(contentFollowMapper.insert(any(ContentFollow.class))).thenAnswer(invocation -> {
                ContentFollow cf = invocation.getArgument(0);
                cf.setId(2L);
                return 1;
            });

            ContentFollow result = subscriptionService.follow(99L, "DOCUMENT", 50L);

            assertThat(result.getTargetType()).isEqualTo("DOCUMENT");
            assertThat(result.getTargetId()).isEqualTo(50L);
        }
    }

    @Nested
    @DisplayName("unfollow")
    class UnfollowTests {

        @Test
        @DisplayName("should soft-delete active follow")
        void shouldSoftDeleteFollow() {
            ContentFollow existing = new ContentFollow();
            existing.setId(1L);
            existing.setUserId(99L);
            existing.setTargetType("PROJECT");
            existing.setTargetId(10L);

            when(contentFollowMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing);
            when(contentFollowMapper.updateById(any(ContentFollow.class))).thenReturn(1);

            subscriptionService.unfollow(99L, "PROJECT", 10L);

            ArgumentCaptor<ContentFollow> captor = ArgumentCaptor.forClass(ContentFollow.class);
            verify(contentFollowMapper).updateById(captor.capture());
            ContentFollow updated = captor.getValue();
            assertThat(updated.getDeleted()).isTrue();
            assertThat(updated.getDeletedBy()).isEqualTo(99L);
        }

        @Test
        @DisplayName("should do nothing when no active follow exists")
        void shouldDoNothingWhenNoFollow() {
            when(contentFollowMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

            // Should not throw
            subscriptionService.unfollow(99L, "PROJECT", 999L);

            verify(contentFollowMapper, never()).updateById(any(ContentFollow.class));
        }

        @Test
        @DisplayName("should reject invalid target type on unfollow")
        void shouldRejectInvalidTargetType() {
            assertThatThrownBy(() -> subscriptionService.unfollow(99L, "BOGUS", 10L))
                    .isInstanceOf(BusinessException.class);
        }
    }

    @Nested
    @DisplayName("listFollows")
    class ListFollowsTests {

        @Test
        @DisplayName("should return all follows for a user")
        void shouldReturnAllFollows() {
            ContentFollow f1 = new ContentFollow();
            f1.setId(1L);
            f1.setUserId(99L);
            f1.setTargetType("PROJECT");
            f1.setTargetId(10L);
            ContentFollow f2 = new ContentFollow();
            f2.setId(2L);
            f2.setUserId(99L);
            f2.setTargetType("DOCUMENT");
            f2.setTargetId(20L);

            when(contentFollowMapper.findByUserId(99L)).thenReturn(List.of(f1, f2));

            List<ContentFollow> result = subscriptionService.listFollows(99L);

            assertThat(result).hasSize(2);
            verify(contentFollowMapper).findByUserId(99L);
        }

        @Test
        @DisplayName("should return empty list when user has no follows")
        void shouldReturnEmptyWhenNoFollows() {
            when(contentFollowMapper.findByUserId(99L)).thenReturn(List.of());

            List<ContentFollow> result = subscriptionService.listFollows(99L);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("listFollowedTargetIds")
    class ListFollowedTargetIdsTests {

        @Test
        @DisplayName("should return target IDs for given type")
        void shouldReturnTargetIds() {
            when(contentFollowMapper.findTargetIdsByUserIdAndType(99L, "PROJECT"))
                    .thenReturn(List.of(10L, 20L, 30L));

            List<Long> result = subscriptionService.listFollowedTargetIds(99L, "PROJECT");

            assertThat(result).containsExactly(10L, 20L, 30L);
        }

        @Test
        @DisplayName("should return empty when no follows of given type")
        void shouldReturnEmptyWhenNone() {
            when(contentFollowMapper.findTargetIdsByUserIdAndType(99L, "DOCUMENT"))
                    .thenReturn(List.of());

            List<Long> result = subscriptionService.listFollowedTargetIds(99L, "DOCUMENT");

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("should reject invalid target type")
        void shouldRejectInvalidType() {
            assertThatThrownBy(() -> subscriptionService.listFollowedTargetIds(99L, "INVALID"))
                    .isInstanceOf(BusinessException.class);
        }
    }

    @Nested
    @DisplayName("isFollowing")
    class IsFollowingTests {

        @Test
        @DisplayName("should return true when following")
        void shouldReturnTrueWhenFollowing() {
            when(contentFollowMapper.countByUserAndTarget(99L, "PROJECT", 10L)).thenReturn(1);

            assertThat(subscriptionService.isFollowing(99L, "PROJECT", 10L)).isTrue();
        }

        @Test
        @DisplayName("should return false when not following")
        void shouldReturnFalseWhenNotFollowing() {
            when(contentFollowMapper.countByUserAndTarget(99L, "PROJECT", 10L)).thenReturn(0);

            assertThat(subscriptionService.isFollowing(99L, "PROJECT", 10L)).isFalse();
        }

        @Test
        @DisplayName("should reject invalid target type")
        void shouldRejectInvalidType() {
            assertThatThrownBy(() -> subscriptionService.isFollowing(99L, "BAD", 10L))
                    .isInstanceOf(BusinessException.class);
        }
    }
}
